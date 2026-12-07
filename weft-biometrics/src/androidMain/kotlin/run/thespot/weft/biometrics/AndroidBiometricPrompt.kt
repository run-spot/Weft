package run.thespot.weft.biometrics

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Reads the enrolled authenticators and reports them as a [BiometricCapability]. */
internal fun androidBiometricCapability(
    context: Context,
    allowDeviceCredential: Boolean,
): BiometricCapability {
    val manager = BiometricManager.from(context)
    val biometricStatus = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
    val strongStatus = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    val deviceCredentialAvailable = deviceCredentialAvailable(context)
    val credentialOnly = allowDeviceCredential && deviceCredentialAvailable && canUseCredential(manager)

    val availability = when {
        biometricStatus == BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
        credentialOnly -> BiometricAvailability.Available
        else -> biometricStatus.toAvailability()
    }
    val strength = when {
        strongStatus == BiometricManager.BIOMETRIC_SUCCESS -> BiometricStrength.Strong
        biometricStatus == BiometricManager.BIOMETRIC_SUCCESS -> BiometricStrength.Weak
        else -> BiometricStrength.None
    }
    return BiometricCapability(
        availability = availability,
        kinds = enrolledBiometricKinds(context),
        strength = strength,
        deviceCredentialAvailable = deviceCredentialAvailable,
    )
}

/** `canAuthenticate(DEVICE_CREDENTIAL)` is only meaningful from API 30. */
private fun canUseCredential(manager: BiometricManager): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        manager.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL) ==
        BiometricManager.BIOMETRIC_SUCCESS

private fun deviceCredentialAvailable(context: Context): Boolean {
    val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    return keyguard?.isDeviceSecure == true
}

private fun Int.toAvailability(): BiometricAvailability = when (this) {
    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NotEnrolled
    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.NoHardware
    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.HardwareUnavailable
    BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
        BiometricAvailability.SecurityUpdateRequired
    BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricAvailability.Unsupported
    else -> BiometricAvailability.Unknown
}

/** Hardware features are the only way Android names the sensor behind an enrolled biometric. */
private fun enrolledBiometricKinds(context: Context): Set<BiometricKind> {
    val packageManager = context.packageManager
    val kinds = buildSet {
        if (packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) {
            add(BiometricKind.Fingerprint)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (packageManager.hasSystemFeature(PackageManager.FEATURE_FACE)) add(BiometricKind.Face)
            if (packageManager.hasSystemFeature(PackageManager.FEATURE_IRIS)) add(BiometricKind.Iris)
        }
    }
    return if (kinds.isEmpty()) setOf(BiometricKind.Unknown) else kinds
}

/**
 * Runs one `androidx.biometric` prompt.
 *
 * `onAuthenticationFailed` is not a result: the system keeps the prompt open after a non-matching
 * finger, so resuming there would close a prompt the user can still satisfy. Cancelling the calling
 * coroutine dismisses the prompt, and Android reports that dismissal through its own callback, which
 * the continuation ignores once it is no longer active.
 */
internal suspend fun authenticateWithBiometricPrompt(
    activity: FragmentActivity,
    request: BiometricPromptRequest,
): BiometricResult = suspendCancellableCoroutine { continuation ->
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (continuation.isActive) continuation.resume(BiometricResult.Succeeded)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (continuation.isActive) {
                    continuation.resume(
                        BiometricResult.Failed(
                            BiometricFailure(
                                reason = errorCode.toFailureReason(),
                                message = errString.toString(),
                            ),
                        ),
                    )
                }
            }

            override fun onAuthenticationFailed() {
                // The system prompt stays open after a non-matching sample.
            }
        },
    )
    val promptInfo = buildPromptInfo(activity, request)
    continuation.invokeOnCancellation { prompt.cancelAuthentication() }
    prompt.authenticate(promptInfo)
}

private fun buildPromptInfo(
    activity: FragmentActivity,
    request: BiometricPromptRequest,
): BiometricPrompt.PromptInfo {
    val builder = BiometricPrompt.PromptInfo.Builder()
        .setTitle(request.title)
        .setConfirmationRequired(request.confirmationRequired)
    request.subtitle?.let(builder::setSubtitle)
    request.description?.let(builder::setDescription)
    if (request.allowDeviceCredential) {
        builder.setAllowedAuthenticators(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        )
    } else {
        builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        // A biometric-only prompt requires a negative button; the app's label wins and the platform
        // string is the fallback so no English copy ships from this library.
        builder.setNegativeButtonText(
            request.cancelLabel ?: activity.getString(android.R.string.cancel),
        )
    }
    return builder.build()
}

private fun Int.toFailureReason(): BiometricFailureReason = when (this) {
    BiometricPrompt.ERROR_USER_CANCELED,
    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
    -> BiometricFailureReason.UserCanceled

    BiometricPrompt.ERROR_CANCELED -> BiometricFailureReason.SystemCanceled
    BiometricPrompt.ERROR_LOCKOUT,
    BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
    -> BiometricFailureReason.LockedOut

    BiometricPrompt.ERROR_TIMEOUT -> BiometricFailureReason.Timeout
    BiometricPrompt.ERROR_NO_BIOMETRICS -> BiometricFailureReason.NotEnrolled
    BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> BiometricFailureReason.PasscodeNotSet
    BiometricPrompt.ERROR_HW_NOT_PRESENT -> BiometricFailureReason.NoHardware
    BiometricPrompt.ERROR_HW_UNAVAILABLE -> BiometricFailureReason.HardwareUnavailable
    BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED -> BiometricFailureReason.SecurityUpdateRequired
    else -> BiometricFailureReason.Unknown
}
