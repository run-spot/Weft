package run.thespot.weft.biometrics

/**
 * The browser runtime of `Biometrics`.
 *
 * The Web platform has no operating-system biometric prompt and no keychain: WebAuthn runs a
 * different ceremony with its own credential model and server verification, so this module does not
 * imitate it. `authenticate` reports [BiometricFailureReason.Unsupported], and the secure store
 * refuses every read and write with the same reason instead of returning an empty value a caller
 * could mistake for "no secret stored".
 */
private class WebBiometricsPlugin(storeName: String) : BiometricsPlugin {
    override val secureStore: SecureStore = UnsupportedSecureStore(storeName)

    override suspend fun capability(allowDeviceCredential: Boolean): BiometricCapability =
        BiometricCapability(availability = BiometricAvailability.Unsupported)

    override suspend fun authenticate(request: BiometricPromptRequest): BiometricResult =
        BiometricResult.Failed(
            BiometricFailure(
                reason = BiometricFailureReason.Unsupported,
                message = "The Web build has no biometric prompt in weft-biometrics. " +
                    "Use WebAuthn behind the app's own server-verified ceremony instead.",
            ),
        )
}

internal actual fun createBiometricsPlugin(config: BiometricsConfig): BiometricsPlugin =
    WebBiometricsPlugin(config.secureStoreName)
