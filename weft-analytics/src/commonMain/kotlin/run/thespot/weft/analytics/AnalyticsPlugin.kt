package run.thespot.weft.analytics

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The analytics capability: one contract for events, screens, identity, and errors.
 *
 * An app installs it once, either through [WeftAnalytics] or through a contribution that resolves to
 * this type, and every screen written against [AnalyticsPlugin] works in a build that ships no
 * provider at all ([NoOpAnalytics]). The plugin is the only place that applies the consent state
 * machine, so an adapter never has to know whether collection is allowed.
 *
 * Calls are never allowed to break the caller: an adapter that throws is reported through [issues]
 * and the remaining adapters still receive the call.
 *
 * ```kotlin
 * val analytics = weft.get<AnalyticsPlugin>()
 * analytics.screen(WeftAnalyticsScreen(name = "record_detail", className = "RecordDetailScreen"))
 * analytics.track(WeftAnalyticsEvent("share_tapped", mapOf("kind" to WeftAnalyticsValue.of("record"))))
 * ```
 */
public interface AnalyticsPlugin {
    /** The current collection state. */
    public val status: StateFlow<WeftAnalyticsStatus>

    /**
     * A mirror of the events that were accepted, for tests, previews, and debug overlays.
     *
     * The flow is a hot stream with no replay; a production build with no mirror simply emits
     * nothing. Values are the sanitized ones that reached the adapters.
     */
    public val events: Flow<WeftAnalyticsEvent>

    /** Repairs, drops, and adapter failures, in the order they happened. */
    public val issues: Flow<WeftAnalyticsIssue>

    /** Records one event. */
    public fun track(event: WeftAnalyticsEvent)

    /** Records one screen view. */
    public fun screen(screen: WeftAnalyticsScreen)

    /** Sets the current user, or clears it with `null` on sign-out. */
    public fun identify(identity: WeftAnalyticsIdentity?)

    /** Updates user properties without changing the identity. */
    public fun setUserProperties(properties: Map<String, WeftAnalyticsValue>)

    /** Reports an error or the marker of a previous run's fatal error. */
    public fun record(error: WeftAnalyticsError)

    /**
     * Attaches keys that a crash reporter shows beside its next report.
     *
     * A build with no [WeftCrashAdapter] ignores this, exactly as it ignores [breadcrumb].
     */
    public fun setCrashKeys(keys: Map<String, String>)

    /** Leaves a breadcrumb in the crash reporter's session log. */
    public fun breadcrumb(message: String, category: String? = null)

    /** Applies the user's consent decision. */
    public fun setConsent(consent: WeftAnalyticsConsent)

    /** Asks every adapter to send what it holds right now. */
    public suspend fun flush()
}
