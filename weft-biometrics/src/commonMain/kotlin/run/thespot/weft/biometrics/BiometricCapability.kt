package run.thespot.weft.biometrics

/**
 * The kinds of biometric authenticator a device can present.
 *
 * Android reports the enrolled kind only through hardware features, so a device may report several
 * kinds at once (for example a fingerprint reader and face unlock). Apple reports one biometry type
 * per context. [Unknown] means the platform answered that biometrics are available without naming
 * the sensor.
 */
public enum class BiometricKind {
    /** A fingerprint reader. */
    Fingerprint,

    /** Face recognition. */
    Face,

    /** Iris recognition. */
    Iris,

    /** The platform reports more than one enrolled biometric kind. */
    Multiple,

    /** Biometrics are available but the platform does not report the sensor kind. */
    Unknown,
}

/**
 * How strongly the platform classifies the enrolled biometric authenticator.
 *
 * [Strong] is the Android `BIOMETRIC_STRONG` class and every Apple `LAContext` biometry type; those
 * authenticators meet the Android compatibility definition for a secure biometric. [Weak] is the
 * Android `BIOMETRIC_WEAK` class, which includes convenience face and iris unlock. [None] means no
 * biometric authenticator is enrolled.
 */
public enum class BiometricStrength {
    /** A class 3 (strong) biometric authenticator. */
    Strong,

    /** A class 2 (weak) biometric authenticator. */
    Weak,

    /** No biometric authenticator is enrolled. */
    None,
}

/** The platform's answer to whether this device can run a biometric prompt right now. */
public enum class BiometricAvailability {
    /** An enrolled biometric authenticator can be used. */
    Available,

    /** The device has biometric hardware, but no biometric credential is enrolled. */
    NotEnrolled,

    /** The device ships no biometric hardware the platform can drive. */
    NoHardware,

    /** Biometric hardware exists but is currently unusable, for example while it is busy. */
    HardwareUnavailable,

    /** The platform locked the biometric authenticator after too many failed attempts. */
    LockedOut,

    /** The device has no screen lock, so no fallback credential and no biometric enrollment. */
    PasscodeNotSet,

    /** A platform security update must be installed before biometrics can be used. */
    SecurityUpdateRequired,

    /** This target has no biometric prompt runtime in `weft-biometrics`. */
    Unsupported,

    /** The platform did not report a recognized state. */
    Unknown,
}

/**
 * What this device and this build can do with biometrics.
 *
 * @param availability whether a prompt can run now. Branch on [isAvailable] before prompting.
 * @param kinds the enrolled biometric sensor kinds, empty when none are enrolled.
 * @param strength the strongest enrolled authenticator class.
 * @param deviceCredentialAvailable whether the device credential (PIN, pattern, passcode) can be
 *   used as the prompt's fallback. A prompt that requests the fallback reports it here first so a
 *   screen can decide whether to offer it.
 */
public data class BiometricCapability(
    public val availability: BiometricAvailability,
    public val kinds: Set<BiometricKind> = emptySet(),
    public val strength: BiometricStrength = BiometricStrength.None,
    public val deviceCredentialAvailable: Boolean = false,
) {
    /** `true` only when a biometric prompt can run now. */
    public val isAvailable: Boolean
        get() = availability == BiometricAvailability.Available

    /** `true` when a strong class authenticator is enrolled. */
    public val supportsStrongBiometrics: Boolean
        get() = strength == BiometricStrength.Strong
}
