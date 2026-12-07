package run.thespot.weft.biometrics

import kotlin.reflect.KClass
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftPlugin

/**
 * Configuration for [Biometrics] before the plugin is installed.
 *
 * @property secureStoreName the Android `SharedPreferences` file name and the Apple Keychain
 *   service. Changing it after values were written makes them unreachable; choose it once per app.
 */
public class BiometricsConfig {
    /** The platform store name. It must not be blank. */
    public var secureStoreName: String = "weft-biometrics"
}

/**
 * The biometric prompt and platform secure store of one app.
 *
 * The plugin owns no policy: the application decides which screens prompt, what copy they show, and
 * what a successful match unlocks. The plugin only reports what the device can do and runs the
 * platform prompt and store.
 */
public interface BiometricsPlugin {
    /** The platform secure store configured for this app. */
    public val secureStore: SecureStore

    /**
     * Reports the current capability.
     *
     * @param allowDeviceCredential count the device PIN, pattern, or passcode as a usable fallback,
     *   which a prompt with `allowDeviceCredential = true` needs.
     */
    public suspend fun capability(allowDeviceCredential: Boolean = false): BiometricCapability

    /**
     * Shows the platform prompt and suspends until it ends.
     *
     * Cancelling the awaiting coroutine dismisses the prompt. The prompt can run only while the
     * calling activity is in the foreground on Android; an Apple prompt requires the app to be
     * active as well.
     */
    public suspend fun authenticate(request: BiometricPromptRequest): BiometricResult
}

/**
 * Native biometric prompt and secure store capability.
 *
 * ```kotlin
 * Weft {
 *     install(Biometrics) {
 *         secureStoreName = "vault"
 *     }
 * }
 * ```
 *
 * Android apps call `initializeWeftBiometrics(applicationContext)` at startup and
 * `attachWeftBiometricsActivity(fragmentActivity)` from the screen that prompts. Apple prompts need
 * no setup beyond the app's `NSFaceIDUsageDescription` Info.plist entry.
 */
public object Biometrics : WeftPlugin<BiometricsConfig, BiometricsPlugin> {
    override val type: KClass<BiometricsPlugin> = BiometricsPlugin::class

    override val pluginName: String = "Biometrics"

    override fun prepare(block: BiometricsConfig.() -> Unit): BiometricsPlugin {
        val config = BiometricsConfig().apply(block)
        require(config.secureStoreName.isNotBlank()) { "secureStoreName must not be blank" }
        return createBiometricsPlugin(config)
    }

    override fun install(plugin: BiometricsPlugin, scope: Weft): Unit = Unit
}

/** Creates the platform runtime for [config]. */
internal expect fun createBiometricsPlugin(config: BiometricsConfig): BiometricsPlugin
