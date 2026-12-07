package run.thespot.weft.biometrics

import android.content.Context
import androidx.fragment.app.FragmentActivity
import java.lang.ref.WeakReference

/**
 * Android runtime state.
 *
 * The plugin is installed from the composition root, which runs before an Activity exists, so the
 * application context arrives through [initializeWeftBiometrics] and the prompting Activity through
 * [attachWeftBiometricsActivity]. The Activity is held weakly: `BiometricPrompt` documents that a
 * retained Activity leaks, and a screen detaches itself in `onDestroy` because the runtime never
 * outlives it.
 */
private object AndroidBiometricsRuntime {
    @Volatile
    var appContext: Context? = null

    @Volatile
    var activity: WeakReference<FragmentActivity>? = null
}

/**
 * Initializes the Android runtime with the application context.
 *
 * Call it once at startup, before installing `Biometrics` in the Weft graph or before the first
 * capability read. The context is stored as `applicationContext`, so passing an Activity is safe.
 */
public fun initializeWeftBiometrics(context: Context) {
    AndroidBiometricsRuntime.appContext = context.applicationContext
}

/**
 * Attaches the Activity a biometric prompt is presented from.
 *
 * Call it from the screen that prompts, typically in `onCreate`, and call
 * [detachWeftBiometricsActivity] from `onDestroy`. Without an attached Activity `authenticate`
 * returns [BiometricFailureReason.NotConfigured] instead of crashing; capability reads and the
 * secure store still work.
 */
public fun attachWeftBiometricsActivity(activity: FragmentActivity) {
    AndroidBiometricsRuntime.activity = WeakReference(activity)
}

/** Detaches [activity] when it is the one attached; other Activities are left alone. */
public fun detachWeftBiometricsActivity(activity: FragmentActivity) {
    if (AndroidBiometricsRuntime.activity?.get() === activity) {
        AndroidBiometricsRuntime.activity = null
    }
}

/** The Android runtime behind `Biometrics`. */
internal class AndroidBiometricsPlugin(
    private val config: BiometricsConfig,
) : BiometricsPlugin {
    override val secureStore: SecureStore by lazy {
        val context = AndroidBiometricsRuntime.appContext
        if (context == null) {
            NotConfiguredSecureStore(config.secureStoreName)
        } else {
            EncryptedPrefsSecureStore(context, config.secureStoreName)
        }
    }

    override suspend fun capability(allowDeviceCredential: Boolean): BiometricCapability {
        val context = AndroidBiometricsRuntime.appContext
            ?: return BiometricCapability(BiometricAvailability.Unsupported)
        return androidBiometricCapability(context, allowDeviceCredential)
    }

    override suspend fun authenticate(request: BiometricPromptRequest): BiometricResult {
        val activity = AndroidBiometricsRuntime.activity?.get()
            ?: return BiometricResult.Failed(
                BiometricFailure(
                    reason = BiometricFailureReason.NotConfigured,
                    message = "Call initializeWeftBiometrics(context) and " +
                        "attachWeftBiometricsActivity(activity) before prompting.",
                ),
            )
        return authenticateWithBiometricPrompt(activity, request)
    }
}

internal actual fun createBiometricsPlugin(config: BiometricsConfig): BiometricsPlugin =
    AndroidBiometricsPlugin(config)

/**
 * The secure store of an app that never called [initializeWeftBiometrics].
 *
 * It refuses reads and writes with [BiometricFailureReason.NotConfigured] so a missing startup call
 * surfaces as an error instead of a silently empty vault.
 */
private class NotConfiguredSecureStore(
    override val name: String,
) : SecureStore {
    override val isPersistent: Boolean
        get() = false

    override suspend fun state(): SecureStoreState = SecureStoreState.NotConfigured

    override suspend fun put(key: String, value: ByteArray): Unit = notConfigured()

    override suspend fun get(key: String): ByteArray? = notConfigured()

    override suspend fun remove(key: String): Unit = notConfigured()

    override suspend fun clear(): Unit = notConfigured()

    private fun notConfigured(): Nothing = throw BiometricException(
        reason = BiometricFailureReason.NotConfigured,
        message = "Call initializeWeftBiometrics(context) before using the secure store.",
    )
}
