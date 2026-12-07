@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package run.thespot.weft.biometrics

import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import swiftPMImport.run.thespot.weft.weft.biometrics.WeftBiometricsBridge
import swiftPMImport.run.thespot.weft.weft.biometrics.WeftBiometricsCapability
import swiftPMImport.run.thespot.weft.weft.biometrics.WeftBiometricsFailure
import swiftPMImport.run.thespot.weft.weft.biometrics.WeftBiometricsOutcome

/**
 * `LAContext` and Keychain behind [BiometricsPlugin], through the `WeftBiometricsKit` Swift package.
 *
 * The façade owns the `LAContext` prompt, its completion handler, and every `SecItem` call; this
 * adapter converts its strings and hexadecimal values into the shared models. An Apple prompt
 * cannot be dismissed by cancelling the coroutine the way Android's `cancelAuthentication` can, so
 * cancellation stops waiting and the system prompt closes on the user's next action.
 */
internal class IosBiometricsPlugin(config: BiometricsConfig) : BiometricsPlugin {
    private val bridge = WeftBiometricsBridge(service = config.secureStoreName)

    override val secureStore: SecureStore = KeychainSecureStore(
        bridge = bridge,
        name = config.secureStoreName,
    )

    override suspend fun capability(allowDeviceCredential: Boolean): BiometricCapability =
        bridge.capabilityWithAllowDeviceCredential(allowDeviceCredential).toCapability()

    override suspend fun authenticate(request: BiometricPromptRequest): BiometricResult =
        suspendCancellableCoroutine { continuation ->
            bridge.authenticateWithReason(
                request.localizedReason(),
                request.allowDeviceCredential,
            ) { outcome ->
                if (continuation.isActive) {
                    continuation.resume(
                        outcome?.toResult() ?: BiometricResult.Failed(
                            BiometricFailure(
                                reason = BiometricFailureReason.Unknown,
                                message = "The biometric prompt ended without an outcome.",
                            ),
                        ),
                    )
                }
            }
        }
}

internal actual fun createBiometricsPlugin(config: BiometricsConfig): BiometricsPlugin =
    IosBiometricsPlugin(config)

/** Keychain generic-password items with `kSecAttrAccessibleWhenUnlockedThisDeviceOnly`. */
private class KeychainSecureStore(
    private val bridge: WeftBiometricsBridge,
    override val name: String,
) : SecureStore {
    override val isPersistent: Boolean
        get() = true

    override suspend fun state(): SecureStoreState = when (bridge.storeState()) {
        "available" -> SecureStoreState.Available
        "locked" -> SecureStoreState.Locked
        else -> SecureStoreState.NotConfigured
    }

    override suspend fun put(key: String, value: ByteArray) {
        requireStoreKey(key)
        bridge.storePutWithKey(key, value.toHex())?.let { throw it.toException() }
    }

    override suspend fun get(key: String): ByteArray? {
        requireStoreKey(key)
        val stored = bridge.storeGetWithKey(key)
        stored.failure?.let { throw it.toException() }
        return stored.hex?.hexToBytes()
    }

    override suspend fun remove(key: String) {
        requireStoreKey(key)
        bridge.storeRemoveWithKey(key)?.let { throw it.toException() }
    }

    override suspend fun clear() {
        bridge.storeClear()?.let { throw it.toException() }
    }
}

internal fun WeftBiometricsCapability.toCapability(): BiometricCapability = BiometricCapability(
    availability = state.toAvailability(),
    kinds = kinds.mapNotNull { (it as? String)?.toBiometricKind() }.toSet(),
    strength = strength.toStrength(),
    deviceCredentialAvailable = deviceCredentialAvailable,
)

internal fun String.toAvailability(): BiometricAvailability = when (this) {
    "available" -> BiometricAvailability.Available
    "not_enrolled" -> BiometricAvailability.NotEnrolled
    "no_hardware" -> BiometricAvailability.NoHardware
    "hardware_unavailable" -> BiometricAvailability.HardwareUnavailable
    "locked_out" -> BiometricAvailability.LockedOut
    "passcode_not_set" -> BiometricAvailability.PasscodeNotSet
    "security_update_required" -> BiometricAvailability.SecurityUpdateRequired
    "unsupported" -> BiometricAvailability.Unsupported
    else -> BiometricAvailability.Unknown
}

internal fun String.toStrength(): BiometricStrength = when (this) {
    "strong" -> BiometricStrength.Strong
    "weak" -> BiometricStrength.Weak
    else -> BiometricStrength.None
}

internal fun String.toBiometricKind(): BiometricKind? = when (this) {
    "fingerprint" -> BiometricKind.Fingerprint
    "face" -> BiometricKind.Face
    "iris" -> BiometricKind.Iris
    "multiple" -> BiometricKind.Multiple
    "unknown" -> BiometricKind.Unknown
    else -> null
}

internal fun WeftBiometricsOutcome.toResult(): BiometricResult {
    if (succeeded) return BiometricResult.Succeeded
    val converted = failure?.toFailure() ?: BiometricFailure(
        reason = BiometricFailureReason.Unknown,
        message = "The biometric prompt ended without a platform failure.",
    )
    return if (canceled) BiometricResult.Canceled(converted) else BiometricResult.Failed(converted)
}

internal fun WeftBiometricsFailure.toFailure(): BiometricFailure = BiometricFailure(
    reason = code.toFailureReason(),
    message = message,
)

internal fun WeftBiometricsFailure.toException(): BiometricException = BiometricException(
    reason = code.toFailureReason(),
    message = message,
)

internal fun String.toFailureReason(): BiometricFailureReason = when (this) {
    "user_canceled" -> BiometricFailureReason.UserCanceled
    "user_fallback" -> BiometricFailureReason.UserFallback
    "system_canceled" -> BiometricFailureReason.SystemCanceled
    "app_canceled" -> BiometricFailureReason.AppCanceled
    "authentication_failed" -> BiometricFailureReason.AuthenticationFailed
    "locked_out" -> BiometricFailureReason.LockedOut
    "not_enrolled" -> BiometricFailureReason.NotEnrolled
    "no_hardware" -> BiometricFailureReason.NoHardware
    "hardware_unavailable" -> BiometricFailureReason.HardwareUnavailable
    "security_update_required" -> BiometricFailureReason.SecurityUpdateRequired
    "passcode_not_set" -> BiometricFailureReason.PasscodeNotSet
    "not_configured" -> BiometricFailureReason.NotConfigured
    "unsupported" -> BiometricFailureReason.Unsupported
    "key_invalidated" -> BiometricFailureReason.KeyInvalidated
    "locked" -> BiometricFailureReason.StorageFailure
    "storage_failure" -> BiometricFailureReason.StorageFailure
    "timeout" -> BiometricFailureReason.Timeout
    else -> BiometricFailureReason.Unknown
}
