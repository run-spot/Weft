package run.thespot.weft.analytics.koin

import run.thespot.weft.analytics.WebGtagAnalyticsAdapter
import run.thespot.weft.analytics.WeftAnalyticsAdapter
import run.thespot.weft.analytics.WeftAnalyticsWeb
import run.thespot.weft.analytics.WeftCrashAdapter

/**
 * The Web installs the gtag adapter only when the page loaded gtag.
 *
 * A page without the script keeps `Off(NoAdapter)`, which is more honest than reporting `Ready` and
 * losing every event. The app injects its measurement id when it installs the plugin itself.
 */
internal actual fun defaultWeftAnalyticsAdapters(): List<WeftAnalyticsAdapter> =
    if (WeftAnalyticsWeb.install()) listOf(WebGtagAnalyticsAdapter()) else emptyList()

/** The Web has no crash reporter; the app supplies one through the same contract. */
internal actual fun defaultWeftCrashAdapters(): List<WeftCrashAdapter> = emptyList()
