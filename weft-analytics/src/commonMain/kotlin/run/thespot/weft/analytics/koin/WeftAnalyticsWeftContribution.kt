package run.thespot.weft.analytics.koin

import org.koin.core.annotation.Single
import run.thespot.weft.analytics.WeftAnalytics
import run.thespot.weft.analytics.WeftCrashAdapter
import run.thespot.weft.analytics.WeftAnalyticsAdapter
import run.thespot.weft.analytics.defaultWeftAnalyticsAdapters
import run.thespot.weft.analytics.defaultWeftCrashAdapters
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution

/**
 * Koin contribution for the analytics capability.
 *
 * It installs [WeftAnalytics] with the adapters this platform can create on its own: Firebase
 * Analytics and Crashlytics on Android once [run.thespot.weft.analytics.initializeWeftAnalytics] has
 * run, Firebase Analytics on iOS once `FirebaseApp` is configured, a no-sink adapter on Desktop, and
 * the `gtag` bridge on the Web when the page loaded it. An app that wants a different provider list
 * installs the plugin itself and leaves this contribution out.
 */
@Single
public class WeftAnalyticsWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(WeftAnalytics) {
            adapters = defaultWeftAnalyticsAdapters()
            crashAdapters = defaultWeftCrashAdapters()
        }
    }
}

/** The event adapters this platform can build without an app decision. */
internal expect fun defaultWeftAnalyticsAdapters(): List<WeftAnalyticsAdapter>

/** The crash reporters this platform can build without an app decision. */
internal expect fun defaultWeftCrashAdapters(): List<WeftCrashAdapter>
