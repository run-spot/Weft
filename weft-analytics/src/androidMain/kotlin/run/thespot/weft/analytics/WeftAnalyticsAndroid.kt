package run.thespot.weft.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

private var analyticsContext: Context? = null

/**
 * Gives the module the application context it needs for Firebase and for the crash sentinel.
 *
 * Call it from the app's entry point before the first screen composes, the same way
 * `initializeWeftAds` and `initializeWeftMedia` are called. Without it,
 * [WeftAnalyticsWeftContribution][run.thespot.weft.analytics.koin.WeftAnalyticsWeftContribution]
 * installs no adapter and the crash sentinel falls back to memory that never survives a restart.
 */
public fun initializeWeftAnalytics(context: Context) {
    analyticsContext = context.applicationContext
}

/** Builds the Firebase Analytics adapter from an explicit context. */
public fun FirebaseAnalyticsAdapter(context: Context): WeftAnalyticsAdapter =
    AndroidFirebaseAnalyticsAdapter(FirebaseAnalytics.getInstance(context.applicationContext))

/** Builds the Crashlytics adapter; Crashlytics reads its own configured `FirebaseApp`. */
public fun FirebaseCrashlyticsAdapter(): WeftCrashAdapter =
    AndroidFirebaseCrashlyticsAdapter(FirebaseCrashlytics.getInstance())

/**
 * `FirebaseAnalytics` behind [WeftAnalyticsAdapter].
 *
 * Events map one-to-one: the event name becomes the Firebase event name and every parameter becomes
 * a `Bundle` entry with its own type. `screen` becomes Firebase's automatic `screen_view` event with
 * `firebase_screen` and `firebase_screen_class`, which is what the Firebase console splits by.
 */
public class AndroidFirebaseAnalyticsAdapter(
    private val firebase: FirebaseAnalytics,
) : WeftAnalyticsAdapter {
    override val name: String = "firebase"

    override fun track(event: WeftAnalyticsEvent) {
        firebase.logEvent(event.name, event.parameters.toBundle())
    }

    override fun screen(screen: WeftAnalyticsScreen) {
        firebase.logEvent(
            FirebaseAnalytics.Event.SCREEN_VIEW,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.SCREEN_NAME, screen.name)
                screen.className?.let { putString(FirebaseAnalytics.Param.SCREEN_CLASS, it) }
                screen.parameters.toBundle().let { putAll(it) }
            },
        )
    }

    override fun identify(identity: WeftAnalyticsIdentity?) {
        firebase.setUserId(identity?.userId)
        identity?.traits?.let { traits -> setUserProperties(traits) }
    }

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
        properties.forEach { (key, value) -> firebase.setUserProperty(key, value.asText()) }
    }

    override suspend fun flush(): Unit = Unit

    override fun close(): Unit = Unit
}

/**
 * `FirebaseCrashlytics` behind [WeftCrashAdapter].
 *
 * Crashlytics wants a `Throwable`, so an [WeftAnalyticsError] becomes a
 * [WeftRecordedException] whose stack trace is the text the app captured. Keys and breadcrumbs go
 * through Crashlytics' own APIs, so they appear beside the report instead of in the log message.
 */
public class AndroidFirebaseCrashlyticsAdapter(
    private val crashlytics: FirebaseCrashlytics,
) : WeftCrashAdapter {
    override val name: String = "crashlytics"

    override fun record(error: WeftAnalyticsError) {
        error.context.forEach { (key, value) -> crashlytics.setCustomKey(key, value) }
        crashlytics.log("${error.kind.name.lowercase()} ${error.name}")
        crashlytics.recordException(
            WeftRecordedException(error.name, error.message, error.stackTrace),
        )
    }

    override fun setKeys(keys: Map<String, String>) {
        keys.forEach { (key, value) -> crashlytics.setCustomKey(key, value) }
    }

    override fun breadcrumb(message: String, category: String?) {
        crashlytics.log(if (category == null) message else "$category: $message")
    }

    override fun flush() {
        crashlytics.sendUnsentReports()
    }
}

/** The exception a recorded error becomes on Android, carrying the captured stack trace text. */
internal class WeftRecordedException(
    name: String,
    message: String,
    stackTrace: String?,
) : Exception("$name: $message") {
    init {
        if (stackTrace != null) {
            setStackTrace(stackTrace.lines().map { line -> StackTraceElement("weft.analytics", line, null, -1) }.toTypedArray())
        }
    }
}

internal fun Map<String, WeftAnalyticsValue>.toBundle(): Bundle = Bundle().apply {
    forEach { (key, value) ->
        when (value) {
            is WeftAnalyticsValue.Text -> putString(key, value.value)
            is WeftAnalyticsValue.Integer -> putLong(key, value.value)
            is WeftAnalyticsValue.Decimal -> putDouble(key, value.value)
            is WeftAnalyticsValue.Flag -> putBoolean(key, value.value)
        }
    }
}
/** The application context an earlier [initializeWeftAnalytics] stored, if any. */
internal fun weftAnalyticsApplicationContext(): Context? = analyticsContext
