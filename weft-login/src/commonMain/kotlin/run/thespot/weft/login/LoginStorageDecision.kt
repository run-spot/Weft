package run.thespot.weft.login

/** The account Weft keeps the Supabase session under. */
internal const val LOGIN_SESSION_KEY: String = "session"

/** The account Weft keeps a pending OAuth PKCE verifier under. */
internal const val LOGIN_PKCE_VERIFIER_KEY: String = "oauth.pkce.verifier"

/** The account Weft keeps the Supabase passkey id of an Android restore key under. */
internal const val LOGIN_RESTORE_PASSKEY_ID_KEY: String = "android.restore.passkey.id"

/** The account Weft keeps the owner of an Android restore key's passkey under. */
internal const val LOGIN_RESTORE_PASSKEY_OWNER_KEY: String = "android.restore.passkey.owner"

/**
 * Every value Weft stores for one signed-in account.
 *
 * Migration moves exactly these accounts. Leaving the restore-key accounts behind would make
 * `signOut()` unable to delete the server-side passkey.
 */
internal val LOGIN_STORAGE_KEYS: List<String> = listOf(
    LOGIN_SESSION_KEY,
    LOGIN_PKCE_VERIFIER_KEY,
    LOGIN_RESTORE_PASSKEY_ID_KEY,
    LOGIN_RESTORE_PASSKEY_OWNER_KEY,
)

/**
 * Why a read of the whole store ended the way it did.
 *
 * The platform adapters turn their own exceptions into this value so the decision functions below
 * stay pure and testable on a host without a Keystore or a Keychain.
 */
internal enum class StorageReadOutcome {
    /** The stored values were read and decoded. */
    Ok,

    /** There is no backing file or Keychain item: first run, or a normal sign-out. */
    Missing,

    /** The backing value is shorter than an IV plus a tag, so it holds no session. */
    Empty,

    /** The platform protection is locked. The values can be read again after it is unlocked. */
    Locked,

    /** The encryption key is gone, so the stored bytes can never be decrypted again. */
    KeyInvalidated,

    /** The bytes are unreadable or not the JSON Weft wrote. Nothing in there can be recovered. */
    Corrupt,

    /** This device cannot open the storage provider at all. */
    Unsupported,
}

/** Whether a write may build on the outcome of the last read. */
internal enum class StorageWritePolicy {
    /** The values can be replaced. */
    Proceed,

    /** The values must be left untouched. */
    Refuse,
}

/** The Keychain status of a read-only probe, normalized for a host test. */
internal enum class KeychainProbe {
    Found,
    NotFound,
    InteractionNotAllowed,
    NotAvailable,
    AuthFailed,
    Other,
}

/**
 * Turns the shape of the store into the public availability.
 *
 * A missing or empty store is available: the first sign-in writes it. A store whose key is gone,
 * whose protection is locked, or whose bytes cannot be read is locked so the caller retries later
 * instead of treating the user as signed out.
 */
internal fun decideAvailability(
    fileExists: Boolean,
    keyPresent: Boolean,
    outcome: StorageReadOutcome,
): LoginStorageAvailability = when {
    outcome == StorageReadOutcome.Unsupported -> LoginStorageAvailability.Unsupported
    !fileExists || outcome == StorageReadOutcome.Missing -> LoginStorageAvailability.Available
    outcome == StorageReadOutcome.Empty -> LoginStorageAvailability.Available
    !keyPresent -> LoginStorageAvailability.Locked
    outcome == StorageReadOutcome.Locked ||
        outcome == StorageReadOutcome.KeyInvalidated ||
        outcome == StorageReadOutcome.Corrupt -> LoginStorageAvailability.Locked
    else -> LoginStorageAvailability.Available
}

/**
 * Decides whether a write may proceed after a read failed.
 *
 * A locked store still holds a session that becomes readable after unlock, so writing over it
 * would destroy it. Corrupt and invalidated stores hold nothing that can be read again, so a fresh
 * sign-in may replace them.
 */
internal fun decideWritePolicy(outcome: StorageReadOutcome): StorageWritePolicy = when (outcome) {
    StorageReadOutcome.Ok,
    StorageReadOutcome.Missing,
    StorageReadOutcome.Empty,
    StorageReadOutcome.Corrupt,
    StorageReadOutcome.KeyInvalidated -> StorageWritePolicy.Proceed
    StorageReadOutcome.Locked,
    StorageReadOutcome.Unsupported -> StorageWritePolicy.Refuse
}

/**
 * Maps a Keychain probe to availability.
 *
 * Reading an item that is not there still proves the Keychain works for this app, while a locked
 * device, an unavailable Keychain, and a refused access control (the user can authenticate) mean
 * the stored session cannot be read yet.
 */
internal fun decideKeychainAvailability(probe: KeychainProbe): LoginStorageAvailability = when (probe) {
    KeychainProbe.Found,
    KeychainProbe.NotFound -> LoginStorageAvailability.Available
    KeychainProbe.InteractionNotAllowed,
    KeychainProbe.NotAvailable,
    KeychainProbe.AuthFailed -> LoginStorageAvailability.Locked
    KeychainProbe.Other -> LoginStorageAvailability.Unsupported
}
