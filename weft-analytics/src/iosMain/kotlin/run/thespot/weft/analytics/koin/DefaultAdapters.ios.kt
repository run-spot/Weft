@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package run.thespot.weft.analytics.koin

import run.thespot.weft.analytics.IosFirebaseAnalyticsAdapter
import run.thespot.weft.analytics.WeftAnalyticsAdapter
import run.thespot.weft.analytics.WeftCrashAdapter
import swiftPMImport.run.thespot.weft.weft.analytics.FIRApp

/**
 * iOS builds the Firebase adapter only once `FirebaseApp` is configured.
 *
 * The adapter caches the default app lazily, so an unconfigured process would log a Firebase error
 * on every event; withholding the adapter instead reports `Off(NoAdapter)` through the plugin until
 * the app has configured Firebase.
 */
internal actual fun defaultWeftAnalyticsAdapters(): List<WeftAnalyticsAdapter> =
    if (FIRApp.defaultApp() == null) {
        emptyList()
    } else {
        listOf(IosFirebaseAnalyticsAdapter())
    }

/** iOS ships no crash reporter of its own; the app supplies one through the same contract. */
internal actual fun defaultWeftCrashAdapters(): List<WeftCrashAdapter> = emptyList()
