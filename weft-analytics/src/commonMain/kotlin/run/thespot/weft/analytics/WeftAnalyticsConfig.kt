package run.thespot.weft.analytics

/**
 * The configuration a [WeftAnalytics] installation takes.
 *
 * The plugin holds no provider by itself: an app puts its providers in [adapters] and
 * [crashAdapters]. An empty [adapters] list is legal and produces a [NoOpAnalytics], so a feature
 * module can record analytics before the app has decided on a provider.
 */
public class WeftAnalyticsConfig {
    /** Event and screen providers, in delivery order. */
    public var adapters: List<WeftAnalyticsAdapter> = emptyList()

    /** Crash reporters, which receive [AnalyticsPlugin.record] only. */
    public var crashAdapters: List<WeftCrashAdapter> = emptyList()

    /** The consent the app already has. [WeftAnalyticsConsent.Unknown] buffers until it is set. */
    public var consent: WeftAnalyticsConsent = WeftAnalyticsConsent.Unknown

    /** How many calls to hold while consent is unknown; the oldest are dropped past this. */
    public var bufferLimit: Int = 200

    /** Turn rule violations and adapter failures into exceptions. Tests and debug builds only. */
    public var failFast: Boolean = false

    /** Report rule violations through [AnalyticsPlugin.issues]. Turned off, they are still repaired. */
    public var strict: Boolean = true

    /** Whether adapters are called in order or in parallel. */
    public var dispatch: WeftAnalyticsDispatch = WeftAnalyticsDispatch.Sequential

    internal fun rules(): WeftAnalyticsRules = WeftAnalyticsRules(strict = strict, failFast = failFast)

    internal fun validate() {
        require(bufferLimit >= 0) { "bufferLimit must not be negative, but was $bufferLimit" }
    }
}
