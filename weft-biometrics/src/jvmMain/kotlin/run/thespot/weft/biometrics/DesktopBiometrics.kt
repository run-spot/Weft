package run.thespot.weft.biometrics

/**
 * The Desktop runtime of `Biometrics`.
 *
 * A JVM process has no platform biometric prompt, so `authenticate` reports
 * [BiometricFailureReason.Unsupported] rather than pretending a prompt ran. The secure store is
 * supplied by the app, because only the app knows whether its host has an OS keychain worth using;
 * the default keeps values in memory and says so through `isPersistent = false`.
 */
internal class DesktopBiometricsPlugin(
    private val store: SecureStore,
) : BiometricsPlugin {
    override val secureStore: SecureStore
        get() = store

    override suspend fun capability(allowDeviceCredential: Boolean): BiometricCapability =
        BiometricCapability(
            availability = BiometricAvailability.Unsupported,
            deviceCredentialAvailable = false,
        )

    override suspend fun authenticate(request: BiometricPromptRequest): BiometricResult =
        BiometricResult.Failed(
            BiometricFailure(
                reason = BiometricFailureReason.Unsupported,
                message = "Desktop has no biometric prompt runtime in weft-biometrics. " +
                    "Gate a Desktop screen on something the host provides instead.",
            ),
        )
}

internal actual fun createBiometricsPlugin(config: BiometricsConfig): BiometricsPlugin =
    DesktopBiometricsPlugin(InMemorySecureStore(config.secureStoreName))

/**
 * Builds a Desktop plugin with a store the app supplies.
 *
 * Pass an OS-keychain-backed [SecureStore] when the Desktop build keeps a real secret; the default
 * [InMemorySecureStore] loses every value when the process ends and is meant for previews, tests,
 * and a Desktop build that stores nothing sensitive.
 */
public fun desktopBiometricsPlugin(
    secureStore: SecureStore = InMemorySecureStore("weft-biometrics-desktop"),
): BiometricsPlugin = DesktopBiometricsPlugin(secureStore)
