package run.thespot.weft.share

import androidx.navigation3.runtime.NavKey

/**
 * How an app wants its links read.
 *
 * @param defaultScheme the scheme a relative push token (`record/42`) is promoted with. Existing
 *   backends put such a token in the push payload, so this is what keeps them working unchanged.
 * @param httpsHosts the hosts this app owns a universal link for. An `http(s)` link to any other host
 *   ends as [WeftDeepLinkResolution.Unhandled] with [WeftDeepLinkMiss.NotALink]: an app that opened
 *   every web link a user taps would be a browser, not an app.
 * @param hostReadyTimeoutMillis how long the handler waits for a navigation host to attach before it
 *   stops looking and leaves the link pending.
 */
public class WeftDeepLinkConfig(
    public val defaultScheme: String = "weft",
    public val httpsHosts: Set<String> = emptySet(),
    public val hostReadyTimeoutMillis: Long = 4_000L,
) {
    init {
        require(defaultScheme.isNotBlank()) { "defaultScheme must not be blank" }
        require(hostReadyTimeoutMillis > 0) { "hostReadyTimeoutMillis must be positive" }
    }
}

/** What the resolver made of a link. */
public sealed interface WeftDeepLinkResolution {
    /** A feature answered the link and built the route. */
    public data class Resolved(
        public val link: WeftLink,
        public val route: NavKey,
        public val deepLink: WeftDeepLink<out NavKey>,
    ) : WeftDeepLinkResolution

    /** No feature answers this link; the app stays where it is. */
    public data class Unhandled(
        public val link: WeftLink,
        public val miss: WeftDeepLinkMiss,
    ) : WeftDeepLinkResolution

    /** The link was a candidate but could not be used. */
    public data class Rejected(
        public val link: WeftLink?,
        public val failure: WeftDeepLinkFailure,
        public val detail: String,
    ) : WeftDeepLinkResolution
}

/** Why no pattern took an otherwise well-formed link. */
public enum class WeftDeepLinkMiss {
    /** The link is a web link to a host this app does not own. */
    NotALink,

    /** No pattern declares the link's scheme. */
    NoSchemeMatch,

    /** A pattern declares the scheme but none declares the host. */
    HostMismatch,

    /** The scheme and host match, but no pattern has this path. */
    PathMismatch,

    /** The path matched, but a required query key is missing. */
    QueryRequired,
}

/** Why a candidate link could not become a route. */
public enum class WeftDeepLinkFailure {
    /** The text is not a link at all. */
    MalformedLink,

    /** A typed parameter's value did not convert, or the feature's route builder returned `null`. */
    InvalidParameter,

    /** The feature's route builder threw. */
    RouteBuildFailed,

    /** A guard refused the route permanently. */
    Blocked,
}

/**
 * Turns link text into a feature's route.
 *
 * The resolver depends on nothing but the entries it is given, so it is created once in the app graph
 * and shared by every platform intake. Two properties matter more than speed:
 *
 * - **Determinism.** The result never depends on the order entries were registered. Patterns are
 *   ranked by literal segment count, then by path length, then by their text form.
 * - **No silent ambiguity.** Two patterns that would tie are rejected in the constructor with
 *   [IllegalArgumentException], so an app fails at start-up instead of routing users at random.
 */
public class WeftDeepLinkResolver(
    entries: List<WeftDeepLinkEntry>,
    private val config: WeftDeepLinkConfig = WeftDeepLinkConfig(),
) {
    private val deepLinks: List<WeftDeepLink<out NavKey>> = entries.flatMap { it.deepLinks }

    init {
        val seen = mutableMapOf<String, WeftLinkPattern>()
        for (deepLink in deepLinks) {
            val key = ambiguityKey(deepLink.pattern)
            val previous = seen.put(key, deepLink.pattern)
            require(previous == null) {
                "duplicate deep link pattern: ${previous?.signature()} and " +
                    "${deepLink.pattern.signature()} match the same links"
            }
        }
    }

    /** Parses and resolves [raw]. */
    public fun resolve(raw: String): WeftDeepLinkResolution {
        val link = try {
            WeftLink.parse(raw)
        } catch (exception: WeftLinkException) {
            return WeftDeepLinkResolution.Rejected(
                link = null,
                failure = WeftDeepLinkFailure.MalformedLink,
                detail = exception.message ?: exception.failure.name,
            )
        }
        return resolve(link)
    }

    /** Resolves an already parsed [link]. */
    public fun resolve(link: WeftLink): WeftDeepLinkResolution {
        val isWeb = isWebScheme(link.scheme)
        if (isWeb && (link.host == null || !config.httpsHosts.contains(link.host))) {
            return WeftDeepLinkResolution.Unhandled(link, WeftDeepLinkMiss.NotALink)
        }
        val candidates = deepLinks.filter { candidate ->
            val pattern = candidate.pattern
            if (isWeb) {
                pattern.isHttpsPattern()
            } else {
                pattern.scheme.equals(link.scheme, ignoreCase = true)
            }
        }
        if (candidates.isEmpty()) {
            return WeftDeepLinkResolution.Unhandled(link, WeftDeepLinkMiss.NoSchemeMatch)
        }
        val hostCandidates = candidates.filter { candidate ->
            candidate.pattern.matchesHost(link)
        }
        if (hostCandidates.isEmpty()) {
            return WeftDeepLinkResolution.Unhandled(link, WeftDeepLinkMiss.HostMismatch)
        }
        val ranked = hostCandidates.sortedWith(
            compareByDescending<WeftDeepLink<out NavKey>> { it.pattern.literalCount }
                .thenByDescending { it.pattern.path.size }
                .thenBy { it.pattern.signature() },
        )
        val shaped = ranked.filter { it.pattern.matchesPath(link) }
        if (shaped.isEmpty()) {
            return WeftDeepLinkResolution.Unhandled(link, WeftDeepLinkMiss.PathMismatch)
        }
        val satisfied = shaped.filter { it.pattern.matchesQuery(link) }
        if (satisfied.isEmpty()) {
            return WeftDeepLinkResolution.Unhandled(link, WeftDeepLinkMiss.QueryRequired)
        }
        val chosen = satisfied.first()
        val pattern = chosen.pattern
        val invalidParameter = pattern.firstInvalidParameter(link)
        if (invalidParameter != null) {
            return WeftDeepLinkResolution.Rejected(
                link = link,
                failure = WeftDeepLinkFailure.InvalidParameter,
                detail = invalidParameter,
            )
        }
        val parameters = pattern.bind(link)
            ?: return WeftDeepLinkResolution.Rejected(
                link = link,
                failure = WeftDeepLinkFailure.InvalidParameter,
                detail = pattern.signature(),
            )
        val route = try {
            chosen.route(parameters)
        } catch (exception: Exception) {
            return WeftDeepLinkResolution.Rejected(
                link = link,
                failure = WeftDeepLinkFailure.RouteBuildFailed,
                detail = exception.message ?: exception::class.simpleName ?: "route builder failed",
            )
        } ?: return WeftDeepLinkResolution.Rejected(
            link = link,
            failure = WeftDeepLinkFailure.InvalidParameter,
            detail = pattern.signature(),
        )
        return WeftDeepLinkResolution.Resolved(link = link, route = route, deepLink = chosen)
    }

    /**
     * Promotes the string a push notification carries into a link and resolves it.
     *
     * A backend that predates this module put a route token (`record/42`) in the notification, not a
     * link, so the three branches are what keep existing notifications working: an absolute link is
     * parsed as written, a leading `/` is dropped, and anything else becomes
     * `"$defaultScheme://$token"`.
     *
     * @param route the notification's route string.
     * @param data extra values the notification carried; they are merged into the query so a pattern
     *   with a required query key still matches, and so a feature can read them from
     *   [WeftLinkParameters.query].
     */
    public fun resolvePushRoute(
        route: String,
        data: Map<String, String> = emptyMap(),
    ): WeftDeepLinkResolution {
        val token = route.trim()
        if (token.isEmpty()) {
            return WeftDeepLinkResolution.Rejected(
                link = null,
                failure = WeftDeepLinkFailure.MalformedLink,
                detail = "the push route is empty",
            )
        }
        val promoted = if (looksAbsolute(token)) {
            token
        } else {
            "${config.defaultScheme}://${token.trimStart('/')}"
        }
        val link = try {
            WeftLink.parse(promoted)
        } catch (exception: WeftLinkException) {
            return WeftDeepLinkResolution.Rejected(
                link = null,
                failure = WeftDeepLinkFailure.MalformedLink,
                detail = exception.message ?: exception.failure.name,
            )
        }
        return resolve(link.withQueryValues(data))
    }

    private fun WeftLinkPattern.matchesHost(link: WeftLink): Boolean = when (host) {
        null -> link.host == null
        else -> host.equals(link.host, ignoreCase = true)
    }

    private fun isWebScheme(scheme: String): Boolean =
        scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)

    private fun looksAbsolute(token: String): Boolean {
        val colon = token.indexOf(':')
        if (colon <= 0) return false
        val scheme = token.substring(0, colon)
        if (!scheme.first().isLetter()) return false
        return scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }
    }
}

/** Adds [values] to this link's query without dropping what the link already carried. */
internal fun WeftLink.withQueryValues(values: Map<String, String>): WeftLink {
    if (values.isEmpty()) return this
    val merged = LinkedHashMap(query)
    for ((key, value) in values) {
        if (key.isBlank()) continue
        merged[key] = (merged[key].orEmpty()) + value
    }
    return copy(query = merged)
}

/**
 * The key two patterns share when they match exactly the same links.
 *
 * Parameters are wildcards, so two patterns with the same scheme, host, path length, and literal
 * positions and values are the same shape whatever their parameter names are: the resolver could not
 * prefer one without looking at registration order.
 */
internal fun ambiguityKey(pattern: WeftLinkPattern): String = buildString {
    append(pattern.scheme.lowercase())
    append('|')
    append(pattern.host?.lowercase() ?: "")
    append('|')
    append(pattern.path.size)
    append('|')
    pattern.path.forEachIndexed { index, segment ->
        when (segment) {
            is WeftLinkSegment.Literal -> {
                append(index).append('=').append(segment.value).append(',')
            }
            is WeftLinkSegment.Parameter -> Unit
        }
    }
    append('|')
    append(pattern.requiredQuery.sorted().joinToString(","))
}
