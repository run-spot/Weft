package run.thespot.weft.analytics

/**
 * What the user has agreed to.
 *
 * [Unknown] is not [Granted]: while consent is unknown the plugin buffers calls in memory and
 * delivers nothing. [Denied] is terminal for the session — the buffered calls are discarded, every
 * adapter is closed, and later calls are dropped.
 */
public enum class WeftAnalyticsConsent {
    /** The app has not asked, or has not answered yet. */
    Unknown,

    /** The user agreed to analytics collection. */
    Granted,

    /** The user refused. Nothing is collected. */
    Denied,
}

/** Why analytics is not collecting. */
public enum class WeftAnalyticsOffReason {
    /** No adapter was configured, so there is nowhere to send anything. */
    NoAdapter,

    /** The user denied consent. */
    ConsentDenied,

    /** Every configured adapter reports that this platform has no sink for it. */
    Unavailable,

    /** The plugin was closed. */
    Closed,
}

/**
 * What the analytics plugin can do right now.
 *
 * A screen can render this to explain why a toggle is on or off, and an app's settings screen can
 * show [Buffering] as \"waiting for consent\". It is a `StateFlow` on [AnalyticsPlugin], so a
 * composable observes it without polling.
 */
public sealed interface WeftAnalyticsStatus {
    /** Nothing is delivered, and [reason] says why. */
    public data class Off(public val reason: WeftAnalyticsOffReason) : WeftAnalyticsStatus

    /**
     * Consent is still unknown; [pending] calls are held in memory.
     *
     * The buffer is deliberately not persisted: it can hold user identifiers, so a process death
     * discards it rather than replaying it on the next launch.
     */
    public data class Buffering(public val pending: Int) : WeftAnalyticsStatus

    /** Consent is granted and [adapters] are receiving calls. */
    public data class Ready(public val adapters: List<String>) : WeftAnalyticsStatus

    /** Some adapters failed but [ready] still receive calls; [failed] are the ones that threw. */
    public data class Degraded(
        public val ready: List<String>,
        public val failed: List<String>,
    ) : WeftAnalyticsStatus
}
