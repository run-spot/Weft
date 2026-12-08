package run.thespot.weft.analytics

/**
 * One analytics provider behind [AnalyticsPlugin].
 *
 * An adapter owns its provider's mapping and nothing else: consent, buffering, rule checks, and
 * failure isolation live in the plugin, so every adapter can assume it is being called with a
 * sanitized value at a moment collection is allowed.
 *
 * An adapter must not throw for a recoverable condition — return `null` from [accept] to filter an
 * event out, or do nothing in [track]. Throwing is for a genuine provider failure; the plugin
 * catches it, reports [WeftAnalyticsIssue.AdapterFailure], and keeps the other adapters working.
 */
public interface WeftAnalyticsAdapter {
    /** Diagnostic name, used in [WeftAnalyticsStatus.Ready] and failure issues. */
    public val name: String

    /**
     * Whether this adapter can reach a provider on this platform.
     *
     * A build that installs only adapters with `providesSink = false` reports
     * [WeftAnalyticsStatus.Off] with [WeftAnalyticsOffReason.Unavailable] instead of pretending to
     * collect. `:weft-analytics` ships such an adapter for Desktop, which has no analytics SDK.
     */
    public val providesSink: Boolean get() = true

    /** Last chance to rewrite or drop an event; return `null` to skip this adapter only. */
    public fun accept(event: WeftAnalyticsEvent): WeftAnalyticsEvent? = event

    /** Sends one event. */
    public fun track(event: WeftAnalyticsEvent)

    /** Sends one screen view. */
    public fun screen(screen: WeftAnalyticsScreen)

    /** Sets or clears the provider's current user. */
    public fun identify(identity: WeftAnalyticsIdentity?)

    /** Updates the provider's user properties. */
    public fun setUserProperties(properties: Map<String, WeftAnalyticsValue>)

    /** Sends whatever the provider holds in memory. */
    public suspend fun flush()

    /** Releases the provider's resources. Called when consent is denied and on app shutdown. */
    public fun close()
}

/**
 * One crash reporter behind [AnalyticsPlugin.record].
 *
 * Crash reporting is a separate provider from event analytics (Crashlytics is not Analytics), so it
 * has its own list and its own contract. An app that configures neither still reports non-fatals as
 * the `weft_non_fatal` event through a [WeftAnalyticsAdapter].
 */
public interface WeftCrashAdapter {
    /** Diagnostic name, used in failure issues. */
    public val name: String

    /** Records one error. */
    public fun record(error: WeftAnalyticsError)

    /** Attaches keys shown with the next report. */
    public fun setKeys(keys: Map<String, String>)

    /** Leaves a breadcrumb beside the session. */
    public fun breadcrumb(message: String, category: String? = null)

    /** Sends what the reporter holds now. */
    public fun flush()
}
