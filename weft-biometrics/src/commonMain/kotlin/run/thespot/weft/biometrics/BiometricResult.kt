package run.thespot.weft.biometrics

/** Why a biometric prompt did not end in a successful match the user confirmed. */
public enum class BiometricFailureReason {
    /** The user dismissed the prompt. */
    UserCanceled,

    /** The platform dismissed the prompt, for example when the app went to the background. */
    SystemCanceled,

    /** The app canceled the prompt, including a cancelled awaiting coroutine. */
    AppCanceled,

    /** The user chose the passcode or password fallback instead of biometrics. */
    UserFallback,

    /** The sensor read the biometric but did not recognize it. The prompt stays open on Android. */
    AuthenticationFailed,

    /** Too many failed attempts; the platform locked the authenticator. */
    LockedOut,

    /** The prompt timed out waiting for the sensor. */
    Timeout,

    /** No biometric credential is enrolled on the device. */
    NotEnrolled,

    /** The device ships no biometric hardware. */
    NoHardware,

    /** Biometric hardware exists but is currently unusable. */
    HardwareUnavailable,

    /** A platform security update must be installed before biometrics can be used. */
    SecurityUpdateRequired,

    /** The device has no screen lock, so no credential can confirm the prompt. */
    PasscodeNotSet,

    /** The prompt asked for a platform runtime this build does not provide. */
    Unsupported,

    /** The consuming app did not initialize the platform runtime before prompting. */
    NotConfigured,

    /** A stored encryption or keychain key became unusable and its values must be written again. */
    KeyInvalidated,

    /** The platform secure store could not read or write. */
    StorageFailure,

    /** The platform reported an error this library does not recognize. */
    Unknown,
}

/**
 * A normalized prompt or secure-store failure.
 *
 * @param reason the reason a screen branches on.
 * @param message platform diagnostic text, suitable for logs and not for the user; the application
 *   owns the user-facing copy.
 */
public data class BiometricFailure(
    public val reason: BiometricFailureReason,
    public val message: String? = null,
)

/** A guarded operation that could not start, raised instead of returning a [BiometricFailure]. */
public class BiometricException(
    public val reason: BiometricFailureReason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** How a biometric prompt ended. */
public sealed interface BiometricResult {
    /** The user matched the biometric (or the fallback credential) and the platform confirmed it. */
    public data object Succeeded : BiometricResult

    /** The user or the platform dismissed the prompt without a match. */
    public data class Canceled(public val failure: BiometricFailure) : BiometricResult

    /** The prompt could not run or ended in a recoverable failure. */
    public data class Failed(public val failure: BiometricFailure) : BiometricResult
}

/** `true` when the prompt ended in a confirmed match. */
public val BiometricResult.isSucceeded: Boolean
    get() = this is BiometricResult.Succeeded
