package run.thespot.weft.analytics.koin

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import run.thespot.weft.analytics.AndroidFirebaseAnalyticsAdapter
import run.thespot.weft.analytics.AndroidFirebaseCrashlyticsAdapter
import run.thespot.weft.analytics.WeftAnalyticsAdapter
import run.thespot.weft.analytics.WeftCrashAdapter
import run.thespot.weft.analytics.weftAnalyticsApplicationContext

internal actual fun defaultWeftAnalyticsAdapters(): List<WeftAnalyticsAdapter> {
    val context = weftAnalyticsApplicationContext() ?: return emptyList()
    return listOf(AndroidFirebaseAnalyticsAdapter(FirebaseAnalytics.getInstance(context)))
}

internal actual fun defaultWeftCrashAdapters(): List<WeftCrashAdapter> =
    listOf(AndroidFirebaseCrashlyticsAdapter(FirebaseCrashlytics.getInstance()))
