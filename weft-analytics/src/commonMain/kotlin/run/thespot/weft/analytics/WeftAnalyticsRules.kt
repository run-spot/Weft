package run.thespot.weft.analytics

/**
 * A provider limit that [WeftAnalyticsRules] enforces before any adapter sees the value.
 *
 * The values come from the Google Analytics 4 collection limits, which are the strictest of the
 * providers this module targets. Enforcing them once in the shared layer keeps two installed
 * providers from receiving different versions of the same event.
 */
public enum class WeftAnalyticsRule {
    /** The event name's length, characters, or reserved prefix/name. */
    EventName,

    /** A parameter's name: length, characters, or duplication. */
    EventParameter,

    /** How many parameters an event carries. */
    EventParameterCount,

    /** A parameter's string value: length or a forbidden character. */
    ParameterValue,

    /** The user id's length or forbidden characters. */
    UserId,

    /** How many user properties one identity update carries. */
    UserPropertyCount,
}

/** Something the analytics layer had to fix, drop, or report. */
public sealed interface WeftAnalyticsIssue {
    /**
     * A value broke a [WeftAnalyticsRule].
     *
     * [detail] names the offending value so an app can fix the call site; it never repeats the
     * value itself, so an issue stream is safe to log.
     */
    public data class RuleViolation(
        public val rule: WeftAnalyticsRule,
        public val detail: String,
    ) : WeftAnalyticsIssue

    /** One adapter threw. The others still received the call. */
    public data class AdapterFailure(
        public val adapter: String,
        public val message: String,
    ) : WeftAnalyticsIssue

    /** Nothing was delivered, and [reason] says why. */
    public data class Dropped(
        public val reason: WeftAnalyticsDropReason,
        public val detail: String,
    ) : WeftAnalyticsIssue
}

/** Why a call never reached a provider. */
public enum class WeftAnalyticsDropReason {
    /** Consent has not been decided yet, and the value did not fit the pre-consent buffer. */
    ConsentUnknown,

    /** The user denied consent. Nothing is retained. */
    ConsentDenied,

    /** A rule rejected the value itself. */
    RuleViolation,

    /** No installed adapter can accept this call. */
    NoSink,

    /** The plugin was closed. */
    Closed,

    /** The pre-consent buffer was full, so its oldest entry was dropped. */
    BufferFull,
}

/**
 * The result of running a value through [WeftAnalyticsRules].
 *
 * [WeftAnalyticsOutcome.Accepted] carries the sanitized value and any violations that were repaired
 * by truncation; [WeftAnalyticsOutcome.Rejected] means the value could not be repaired and must not
 * be delivered.
 */
public sealed interface WeftAnalyticsOutcome<out T> {
    /** What went wrong while sanitizing. */
    public val violations: List<WeftAnalyticsIssue.RuleViolation>

    /** The sanitized value, safe to hand to adapters. */
    public data class Accepted<T>(
        public val value: T,
        override val violations: List<WeftAnalyticsIssue.RuleViolation> = emptyList(),
    ) : WeftAnalyticsOutcome<T>

    /** The value was dropped; [violations] says why. */
    public data class Rejected(
        override val violations: List<WeftAnalyticsIssue.RuleViolation>,
    ) : WeftAnalyticsOutcome<Nothing>
}

/**
 * Applies the provider collection limits once, before fan-out.
 *
 * Values are repaired where repair is lossless enough (a long string is truncated, a control
 * character is removed) and dropped where it is not (an event name that breaks the character rule,
 * a reserved event name). Every repair and drop is reported as a [WeftAnalyticsIssue.RuleViolation]
 * when [strict] is on; [failFast] turns the same condition into an exception for tests and debug
 * builds.
 */
public class WeftAnalyticsRules(
    public val strict: Boolean = true,
    public val failFast: Boolean = false,
) {
    /** Sanitizes [event], or rejects it when its name cannot be delivered. */
    public fun normalize(event: WeftAnalyticsEvent): WeftAnalyticsOutcome<WeftAnalyticsEvent> {
        val violations = mutableListOf<WeftAnalyticsIssue.RuleViolation>()
        if (reportName(WeftAnalyticsRule.EventName, "event name", event.name, violations) != null) {
            return WeftAnalyticsOutcome.Rejected(violations.toList())
        }
        val parameters = normalizeParameters(event.parameters, violations)
        return WeftAnalyticsOutcome.Accepted(event.copy(parameters = parameters), violations.toList())
    }

    /** Sanitizes [screen]; the screen name follows the event-name rules. */
    public fun normalize(screen: WeftAnalyticsScreen): WeftAnalyticsOutcome<WeftAnalyticsScreen> {
        val violations = mutableListOf<WeftAnalyticsIssue.RuleViolation>()
        if (reportName(WeftAnalyticsRule.EventName, "screen name", screen.name, violations) != null) {
            return WeftAnalyticsOutcome.Rejected(violations.toList())
        }
        val className = screen.className?.let { value ->
            cleanText(value, MAX_EVENT_NAME_LENGTH).also { cleaned ->
                if (cleaned != value) {
                    violation(
                        WeftAnalyticsRule.EventName,
                        "screen class name was truncated to $MAX_EVENT_NAME_LENGTH characters",
                        violations,
                    )
                }
            }
        }
        val parameters = normalizeParameters(screen.parameters, violations)
        return WeftAnalyticsOutcome.Accepted(
            screen.copy(className = className, parameters = parameters),
            violations.toList(),
        )
    }

    /** Sanitizes [identity]; a user id that only needed truncation is accepted. */
    public fun normalize(
        identity: WeftAnalyticsIdentity,
    ): WeftAnalyticsOutcome<WeftAnalyticsIdentity> {
        val violations = mutableListOf<WeftAnalyticsIssue.RuleViolation>()
        val userId = cleanText(identity.userId, MAX_USER_ID_LENGTH)
        if (userId.isEmpty()) {
            violation(WeftAnalyticsRule.UserId, "user id is empty after removing control characters", violations)
            return WeftAnalyticsOutcome.Rejected(violations.toList())
        }
        if (userId.length != identity.userId.length) {
            violation(
                WeftAnalyticsRule.UserId,
                "user id was truncated to $MAX_USER_ID_LENGTH characters",
                violations,
            )
        }
        val traits = when (val outcome = normalizeUserProperties(identity.traits)) {
            is WeftAnalyticsOutcome.Accepted -> {
                violations += outcome.violations
                outcome.value
            }
            is WeftAnalyticsOutcome.Rejected -> {
                violations += outcome.violations
                emptyMap()
            }
        }
        return WeftAnalyticsOutcome.Accepted(
            identity.copy(userId = userId, traits = traits),
            violations.toList(),
        )
    }

    /** Sanitizes one user-property update, keeping at most [MAX_USER_PROPERTY_COUNT] entries. */
    public fun normalizeUserProperties(
        properties: Map<String, WeftAnalyticsValue>,
    ): WeftAnalyticsOutcome<Map<String, WeftAnalyticsValue>> {
        val violations = mutableListOf<WeftAnalyticsIssue.RuleViolation>()
        val accepted = LinkedHashMap<String, WeftAnalyticsValue>()
        for ((name, value) in properties) {
            if (accepted.size >= MAX_USER_PROPERTY_COUNT) {
                violation(
                    WeftAnalyticsRule.UserPropertyCount,
                    "more than $MAX_USER_PROPERTY_COUNT user properties in one update; the rest were dropped",
                    violations,
                )
                break
            }
            val sanitized = cleanText(name, MAX_PARAMETER_NAME_LENGTH)
            if (sanitized != name) {
                violation(
                    WeftAnalyticsRule.EventParameter,
                    "user property name was truncated to $MAX_PARAMETER_NAME_LENGTH characters",
                    violations,
                )
            }
            accepted[sanitized] = sanitizeValue(sanitized, value, violations)
        }
        return WeftAnalyticsOutcome.Accepted(accepted, violations.toList())
    }

    private fun normalizeParameters(
        parameters: Map<String, WeftAnalyticsValue>,
        violations: MutableList<WeftAnalyticsIssue.RuleViolation>,
    ): Map<String, WeftAnalyticsValue> {
        val accepted = LinkedHashMap<String, WeftAnalyticsValue>()
        for ((name, value) in parameters) {
            if (accepted.size >= MAX_PARAMETER_COUNT) {
                violation(
                    WeftAnalyticsRule.EventParameterCount,
                    "more than $MAX_PARAMETER_COUNT parameters in one event; the rest were dropped",
                    violations,
                )
                break
            }
            val problem = invalidName(name, MAX_PARAMETER_NAME_LENGTH)
            if (problem != null) {
                violation(WeftAnalyticsRule.EventParameter, "parameter name $problem", violations)
                continue
            }
            accepted[name] = sanitizeValue(name, value, violations)
        }
        return accepted
    }

    private fun sanitizeValue(
        name: String,
        value: WeftAnalyticsValue,
        violations: MutableList<WeftAnalyticsIssue.RuleViolation>,
    ): WeftAnalyticsValue {
        if (value !is WeftAnalyticsValue.Text) return value
        val limit = LONG_TEXT_PARAMETERS[name] ?: MAX_PARAMETER_TEXT_LENGTH
        val cleaned = cleanText(value.value, limit)
        if (cleaned != value.value) {
            violation(
                WeftAnalyticsRule.ParameterValue,
                "the value of \"$name\" was shortened to $limit characters",
                violations,
            )
        }
        return WeftAnalyticsValue.Text(cleaned)
    }

    /** Returns the reason [name] cannot be an event or screen name, or `null` when it can. */
    private fun reportName(
        rule: WeftAnalyticsRule,
        label: String,
        name: String,
        violations: MutableList<WeftAnalyticsIssue.RuleViolation>,
    ): String? {
        val problem = invalidName(name, MAX_EVENT_NAME_LENGTH) ?: reservedNameProblem(name)
        if (problem != null) violation(rule, "$label $problem", violations)
        return problem
    }

    private fun invalidName(name: String, maxLength: Int): String? = when {
        name.isEmpty() -> "is empty"
        name.length > maxLength -> "is ${name.length} characters, more than $maxLength"
        !isAsciiLetter(name.first()) -> "must start with a letter"
        name.any { !isNameCharacter(it) } -> "may only use letters, digits, and underscores"
        else -> null
    }

    private fun reservedNameProblem(name: String): String? {
        val prefix = RESERVED_NAME_PREFIXES.firstOrNull { name.startsWith(it) }
        return when {
            prefix != null -> "may not use the reserved \"$prefix\" prefix"
            name in RESERVED_EVENT_NAMES -> "is collected automatically and may not be sent again"
            else -> null
        }
    }

    private fun violation(
        rule: WeftAnalyticsRule,
        detail: String,
        violations: MutableList<WeftAnalyticsIssue.RuleViolation>,
    ) {
        if (failFast) throw IllegalArgumentException("$rule: $detail")
        if (strict) violations += WeftAnalyticsIssue.RuleViolation(rule, detail)
    }

    public companion object {
        /** Google Analytics truncates event names past 40 characters. */
        public const val MAX_EVENT_NAME_LENGTH: Int = 40

        /** One event carries at most 25 parameters. */
        public const val MAX_PARAMETER_COUNT: Int = 25

        /** Parameter and user-property names stop at 40 characters. */
        public const val MAX_PARAMETER_NAME_LENGTH: Int = 40

        /** A parameter string value stops at 100 characters unless [LONG_TEXT_PARAMETERS] says otherwise. */
        public const val MAX_PARAMETER_TEXT_LENGTH: Int = 100

        /** One identity update carries at most 25 user properties. */
        public const val MAX_USER_PROPERTY_COUNT: Int = 25

        /** A user id stops at 256 characters. */
        public const val MAX_USER_ID_LENGTH: Int = 256

        /** Names these prefixes belong to the provider's own automatic collection. */
        public val RESERVED_NAME_PREFIXES: Set<String> = setOf("firebase_", "google_", "ga_")

        /** Events the provider collects itself, so sending them again is a duplicate. */
        public val RESERVED_EVENT_NAMES: Set<String> = setOf(
            "ad_impression",
            "app_exception",
            "app_remove",
            "app_store_refund",
            "app_update",
            "dynamic_link_app_open",
            "error",
            "first_open",
            "in_app_purchase",
            "os_update",
            "screen_view",
            "session_start",
            "user_engagement",
        )

        /** Parameter names the provider keeps whole despite [MAX_PARAMETER_TEXT_LENGTH]. */
        public val LONG_TEXT_PARAMETERS: Map<String, Int> = mapOf(
            "page_location" to 1000,
            "page_referrer" to 420,
            "page_title" to 300,
        )
    }
}

/** Removes control characters and truncates [text] to [limit] characters. */
internal fun cleanText(text: String, limit: Int): String {
    val stripped = buildString(text.length) {
        for (character in text) {
            if (character.code < 0x20 || character.code == 0x7f) continue
            append(character)
        }
    }
    return if (stripped.length <= limit) stripped else stripped.take(limit)
}

private fun isAsciiLetter(character: Char): Boolean =
    character in 'a'..'z' || character in 'A'..'Z'

private fun isNameCharacter(character: Char): Boolean =
    isAsciiLetter(character) || character in '0'..'9' || character == '_'
