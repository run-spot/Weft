package run.thespot.weft.analytics

/**
 * One thing that happened in the app.
 *
 * `name` and the parameter keys are checked against the provider limits in [WeftAnalyticsRules]
 * once, before any adapter sees the event, so two providers cannot disagree about what they
 * received.
 */
public data class WeftAnalyticsEvent(
    public val name: String,
    public val parameters: Map<String, WeftAnalyticsValue> = emptyMap(),
)

/**
 * One screen the user is looking at.
 *
 * [className] carries the screen's implementation name for providers that split views by class
 * (`firebase_screen_class` on Android, `screen_class` elsewhere); [name] is the human-readable
 * screen identity the app chooses.
 */
public data class WeftAnalyticsScreen(
    public val name: String,
    public val className: String? = null,
    public val parameters: Map<String, WeftAnalyticsValue> = emptyMap(),
)

/**
 * The user this device belongs to.
 *
 * [userId] is whatever the app's backend calls the user (an opaque id, never an e-mail address, a
 * phone number, or a name). Pass `null` to [AnalyticsPlugin.identify] to clear it on sign-out.
 */
public data class WeftAnalyticsIdentity(
    public val userId: String,
    public val traits: Map<String, WeftAnalyticsValue> = emptyMap(),
)

/**
 * An error worth reporting.
 *
 * [WeftAnalyticsErrorKind.NonFatal] covers exceptions the app caught and handled,
 * [WeftAnalyticsErrorKind.HandledFatal] an error the app decided ends the session, and
 * [WeftAnalyticsErrorKind.PreviousRunCrash] the fatal error of a process that could not report its
 * own death — see [WeftCrashSentinel].
 */
public data class WeftAnalyticsError(
    public val kind: WeftAnalyticsErrorKind,
    public val name: String,
    public val message: String,
    public val stackTrace: String? = null,
    public val context: Map<String, String> = emptyMap(),
)

/** Which layer observed the reported error. */
public enum class WeftAnalyticsErrorKind {
    /** The app caught the exception and kept running. */
    NonFatal,

    /** The app caught the exception and its own policy ends the session. */
    HandledFatal,

    /** A previous process died without reporting; the next launch reports the marker. */
    PreviousRunCrash,
}
