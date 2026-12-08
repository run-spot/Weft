package run.thespot.weft.analytics

/**
 * How [CompositeAnalytics] calls its adapters.
 *
 * [Sequential] is the default: adapters are called in the order they were installed, which is what
 * a test or a provider that needs the identity set before the event relies on. [Concurrent] trades
 * that ordering for latency when a screen fans out to several network providers; failures are still
 * isolated and reported either way.
 */
public enum class WeftAnalyticsDispatch {
    /** Call adapters one after another, in installation order. */
    Sequential,

    /** Call every adapter on its own coroutine. Ordering between adapters is not preserved. */
    Concurrent,
}
