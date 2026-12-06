package run.thespot.weft.push

import android.content.Context

/**
 * Supplies the Android application context that local notification presentation and permission
 * checks need.
 *
 * A Firebase-configured app can read that context from its default `FirebaseApp`, but presenting a
 * local notification and reading the notification authorization work without Firebase: they only
 * need the app context. An app that installs [LocalPush] - no Google services file at all - calls
 * this once from its entry point, before the runtime presents anything.
 */
public object WeftPushAndroid {
    @Volatile
    private var applicationContext: Context? = null

    /** Keeps the application context; an Activity context is never retained. */
    public fun initialize(context: Context) {
        applicationContext = context.applicationContext
    }

    internal fun currentApplicationContext(): Context? = applicationContext
}

/**
 * The context the platform notification service uses.
 *
 * The app-supplied context wins so a build without Firebase works; otherwise the default
 * `FirebaseApp` supplies it, which keeps an app that configured Firebase before calling
 * [WeftPushAndroid.initialize] working. When neither exists the caller gets a [PushException] with
 * the setup step instead of the provider SDK's internal state exception.
 */
internal fun androidPushContext(): Context =
    WeftPushAndroid.currentApplicationContext()
        ?: runCatching { com.google.firebase.FirebaseApp.getInstance().applicationContext }.getOrNull()
        ?: throw PushException(
            "Push needs an Android application context: call WeftPushAndroid.initialize(context) " +
                "from the app, or configure the default FirebaseApp.",
        )
