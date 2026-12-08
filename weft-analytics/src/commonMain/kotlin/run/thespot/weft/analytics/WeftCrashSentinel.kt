package run.thespot.weft.analytics

/**
 * Where [WeftCrashSentinel] keeps its \"session is open\" marker.
 *
 * A process cannot report its own death, so the only reliable signal is the marker the previous
 * launch left behind. The store is deliberately tiny and app-private: Android
 * `SharedPreferences`, iOS `NSUserDefaults`, a temp file on the JVM, and `localStorage` on the Web.
 */
public interface WeftCrashSentinelStore {
    /** Whether a previous session was still marked open, which means it did not exit cleanly. */
    public fun wasSessionOpen(): Boolean

    /** Marks this session as running. */
    public fun openSession()

    /** Clears the marker on a clean exit or a background transition. */
    public fun closeSession()
}

/**
 * Creates the platform store.
 *
 * @param name the key or file name to use, so two apps on one host do not share a marker.
 */
public expect fun createWeftCrashSentinelStore(
    name: String = "weft.analytics.session",
): WeftCrashSentinelStore

/**
 * Reports a fatal error that a killed process could not report itself.
 *
 * Call [start] once, before the first screen is composed, and [markCleanExit] when the app goes to
 * the background. If the marker from the previous run was still open, [start] records
 * [WeftAnalyticsErrorKind.PreviousRunCrash] and returns `true`.
 *
 * ```kotlin
 * val sentinel = WeftCrashSentinel(createWeftCrashSentinelStore(), analytics)
 * sentinel.start()
 * ```
 *
 * The module never installs the platform's uncaught-exception handler: that handler belongs to the
 * app (it may already be Crashlytics'), and taking it would silently disable the app's own policy.
 * An app that has one calls [AnalyticsPlugin.record] with [WeftAnalyticsErrorKind.HandledFatal]
 * before it rethrows.
 */
public class WeftCrashSentinel(
    private val store: WeftCrashSentinelStore,
    private val analytics: AnalyticsPlugin,
) {
    /** Records the previous run's fatal error when there was one, then opens this session. */
    public fun start(): Boolean {
        val crashed = store.wasSessionOpen()
        store.openSession()
        if (crashed) {
            analytics.record(
                WeftAnalyticsError(
                    kind = WeftAnalyticsErrorKind.PreviousRunCrash,
                    name = PREVIOUS_RUN_CRASH,
                    message = "the previous session did not close cleanly",
                ),
            )
        }
        return crashed
    }

    /** Clears the marker; call it when the app reaches a known-good state. */
    public fun markCleanExit() {
        store.closeSession()
    }

    public companion object {
        /** The error name a previous run's crash is reported under. */
        public const val PREVIOUS_RUN_CRASH: String = "previous_run_crash"
    }
}
