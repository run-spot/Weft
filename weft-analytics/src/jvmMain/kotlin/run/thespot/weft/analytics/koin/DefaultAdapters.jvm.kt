package run.thespot.weft.analytics.koin

import run.thespot.weft.analytics.DesktopAnalyticsAdapter
import run.thespot.weft.analytics.WeftAnalyticsAdapter
import run.thespot.weft.analytics.WeftCrashAdapter

/** Desktop has no analytics sink; the no-sink adapter makes that visible in the plugin status. */
internal actual fun defaultWeftAnalyticsAdapters(): List<WeftAnalyticsAdapter> =
    listOf(DesktopAnalyticsAdapter())

internal actual fun defaultWeftCrashAdapters(): List<WeftCrashAdapter> = emptyList()
