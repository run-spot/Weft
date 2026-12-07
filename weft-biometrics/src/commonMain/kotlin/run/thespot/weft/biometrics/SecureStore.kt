package run.thespot.weft.biometrics

/** Whether a [SecureStore] can keep values and whether they survive the process. */
public enum class SecureStoreState {
    /** The store is usable now. */
    Available,

    /** The store exists but its platform protection is not unlocked (for example a locked device). */
    Locked,

    /** The platform runtime was not initialized, so no store was opened. */
    NotConfigured,

    /** This target has no platform secure store in `weft-biometrics`. */
    Unsupported,
}

/**
 * A small key-value store whose platform implementation keeps values encrypted at rest.
 *
 * The Android runtime writes to a private `SharedPreferences` file with AES-256-GCM values whose
 * key never leaves the Android Keystore. The Apple runtime writes Keychain generic-password items
 * with `kSecAttrAccessibleWhenUnlockedThisDeviceOnly`. Desktop and Web have no such store: Desktop
 * uses a caller-supplied store (the default only lives in memory) and Web reports
 * [SecureStoreState.Unsupported] and refuses to write, so a secret is never silently dropped.
 *
 * The store keeps opaque bytes; the application owns serialization and key names. Values are not
 * bound to a biometric prompt in this version: a prompt proves the user is present, and the store
 * protects values at rest behind the device unlock. See `docs/architecture/biometrics.md`.
 */
public interface SecureStore {
    /** The store's name: the `SharedPreferences` file name or the Keychain service. */
    public val name: String

    /** `false` when values live only in this process and are lost when it ends. */
    public val isPersistent: Boolean

    /** Reports whether the store can be used right now. */
    public suspend fun state(): SecureStoreState

    /**
     * Writes [value] under [key], replacing an existing value.
     *
     * @throws BiometricException with [BiometricFailureReason.StorageFailure] when the platform
     *   store refuses the write, and [BiometricFailureReason.Unsupported] on a target without a
     *   usable store.
     */
    public suspend fun put(key: String, value: ByteArray)

    /** Reads the value under [key], or `null` when no value is stored. */
    public suspend fun get(key: String): ByteArray?

    /** Removes the value under [key] and does nothing when it is absent. */
    public suspend fun remove(key: String)

    /** Removes every value this store keeps. */
    public suspend fun clear()
}

/** Longer keys are rejected: a key is an identifier, not a payload. */
private const val MAX_STORE_KEY_LENGTH: Int = 200

/** Rejects an unusable key before the platform store sees it. */
internal fun requireStoreKey(key: String): String {
    require(key.isNotBlank()) { "key must not be blank" }
    require(key.length <= MAX_STORE_KEY_LENGTH) {
        "key must be at most $MAX_STORE_KEY_LENGTH characters"
    }
    require(key.none { it.isISOControl() }) { "key must not contain control characters" }
    return key
}

/**
 * A process-local store.
 *
 * It is the Desktop default and the test double for the shared contract. It keeps values in a map
 * without encryption and reports `isPersistent = false`, so a caller can tell it apart from a
 * platform store that protects values at rest. Never use it for a secret that must survive a
 * restart or leave the process, and never let it stand in for the mobile stores in a shipped app.
 */
public class InMemorySecureStore(
    override val name: String = "weft-biometrics-memory",
) : SecureStore {
    private val values = mutableMapOf<String, ByteArray>()

    override val isPersistent: Boolean
        get() = false

    override suspend fun state(): SecureStoreState = SecureStoreState.Available

    override suspend fun put(key: String, value: ByteArray) {
        values[requireStoreKey(key)] = value.copyOf()
    }

    override suspend fun get(key: String): ByteArray? = values[requireStoreKey(key)]?.copyOf()

    override suspend fun remove(key: String) {
        values.remove(requireStoreKey(key))
    }

    override suspend fun clear() {
        values.clear()
    }
}

/**
 * The store of a target without a platform keystore.
 *
 * Reads answer `null` and writes fail with [BiometricFailureReason.Unsupported] instead of
 * pretending to keep a secret.
 */
internal class UnsupportedSecureStore(
    override val name: String,
) : SecureStore {
    override val isPersistent: Boolean
        get() = false

    override suspend fun state(): SecureStoreState = SecureStoreState.Unsupported

    override suspend fun put(key: String, value: ByteArray): Unit = unsupported()

    override suspend fun get(key: String): ByteArray? = unsupported()

    override suspend fun remove(key: String): Unit = unsupported()

    override suspend fun clear(): Unit = unsupported()

    private fun unsupported(): Nothing = throw BiometricException(
        reason = BiometricFailureReason.Unsupported,
        message = "This target has no platform secure store in weft-biometrics.",
    )
}

/** Lowercase hexadecimal, used to carry bytes across the Objective-C bridge without base64. */
internal fun ByteArray.toHex(): String {
    val digits = "0123456789abcdef"
    val out = StringBuilder(size * 2)
    for (byte in this) {
        val value = byte.toInt() and 0xFF
        out.append(digits[value ushr 4])
        out.append(digits[value and 0x0F])
    }
    return out.toString()
}

/** Decodes [this] lowercase or uppercase hexadecimal, or returns `null` when it is malformed. */
internal fun String.hexToBytes(): ByteArray? {
    if (length % 2 != 0) return null
    val out = ByteArray(length / 2)
    for (index in out.indices) {
        val high = this[index * 2].digitToIntOrNull(16) ?: return null
        val low = this[index * 2 + 1].digitToIntOrNull(16) ?: return null
        out[index] = ((high shl 4) or low).toByte()
    }
    return out
}
