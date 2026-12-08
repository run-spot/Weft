package run.thespot.weft.login

import kotlinx.coroutines.flow.StateFlow

/** A signed-in Supabase user returned by Auth. */
public data class LoginUser(
    public val id: String,
    public val email: String?,
    public val phone: String?,
    /** JSON object containing Supabase user metadata, retained without lossy field mapping. */
    public val metadataJson: String,
)

/** Supabase access and refresh tokens with the account that owns them. */
public data class LoginSession(
    public val accessToken: String,
    public val refreshToken: String,
    public val expiresAtEpochSeconds: Long,
    public val user: LoginUser,
)

/** OAuth URL that the host app opens in the system browser. */
public data class LoginAuthorizationRequest(
    public val authorizationUrl: String,
    public val redirectUri: String,
)

/**
 * The active Weft login capability.
 *
 * Call [initialize] once with platform-protected storage before starting an OAuth flow. The
 * Android and iOS source sets provide convenience overloads backed by Android Keystore and
 * Keychain respectively.
 */
public interface LoginPlugin {
    /** Session state, updated after sign-in, restore, refresh, and sign-out. */
    public val session: StateFlow<LoginSession?>

    /**
     * Loads the persisted session while retaining any pending PKCE verifier in platform storage.
     *
     * @return the stored session, or `null` when the store holds none or throws while being read; a
     *   throwing [LoginStorage] that is not a [StatefulLoginStorage] is reported as
     *   [LoginStorageAvailability.Available] with a `null` session, because its state cannot be probed.
     */
    public suspend fun initialize(storage: LoginStorage): LoginSession?

    /** Builds a Supabase OAuth Authorization Code with PKCE URL for [provider]. */
    public suspend fun beginOAuthSignIn(
        provider: String,
        scopes: List<String> = emptyList(),
    ): LoginAuthorizationRequest

    /** Exchanges the `code` in a registered app callback URL for a Supabase session. */
    public suspend fun completeOAuthSignIn(callbackUrl: String): LoginSession

    /** Refreshes the current session, or returns `null` when no session is stored. */
    public suspend fun refreshSession(): LoginSession?

    /**
     * Signs out the current Supabase session and removes any registered restore-key record.
     * On Android, call the platform `signOut(context)` overload to clear Credential Manager too.
     */
    public suspend fun signOut()
}

/** Platform-protected key-value storage used for tokens and pending PKCE verifiers. */
public interface LoginStorage {
    public suspend fun get(key: String): String?

    public suspend fun put(key: String, value: String)

    public suspend fun remove(key: String)
}

/**
 * Whether platform-protected storage can be read and written right now.
 *
 * A locked store is not an empty store: its contents are still there and become readable again
 * after the device is unlocked, so Weft never overwrites or deletes them while the state is
 * [Locked]. A corrupt store is reported as [Locked] too, because the public contract has no
 * separate value; the internal read outcome keeps the two apart for callers inside this module.
 */
public enum class LoginStorageAvailability {
    /** The store can be read and written. */
    Available,

    /** The store exists but its platform protection is locked, or its contents cannot be read. */
    Locked,

    /** This platform has no storage Weft can use. */
    Unsupported,
}

/**
 * A [LoginStorage] that can say why it is unusable.
 *
 * The method lives on its own interface because adding a member to [LoginStorage] would break the
 * binaries of implementations and consumers that were compiled against the earlier shape.
 */
public interface StatefulLoginStorage : LoginStorage {
    /** Reports whether the store can be used right now, without changing stored values. */
    public suspend fun availability(): LoginStorageAvailability
}

/**
 * A [LoginPlugin] whose storage binding can be replaced and observed.
 *
 * The three members live on this sub-interface so [LoginPlugin] keeps its exact six members and
 * stays source- and binary-compatible. An app opts in by casting the resolved plugin:
 *
 * ```kotlin
 * val login = weft.get<LoginPlugin>()
 * val stateful = login as? StatefulLoginPlugin
 * ```
 *
 * `weft.getOrNull<StatefulLoginPlugin>()` does not work: the runtime registers one plugin per
 * plugin type, which is `LoginPlugin::class`, so a lookup keyed by this sub-interface never finds
 * the instance.
 */
public interface StatefulLoginPlugin : LoginPlugin {
    /** The last availability the plugin observed. Starts at [LoginStorageAvailability.Available]. */
    public val storageAvailability: StateFlow<LoginStorageAvailability>

    /**
     * Moves the stored login values to [storage] and binds it.
     *
     * The values are copied and read back before the old store loses anything, so a failure leaves
     * both the old contents and the old binding in place.
     *
     * @return the migrated session, or `null` when the old store held no session.
     * @throws LoginException `storage_locked` when the old store cannot be read,
     *   `storage_conflict` when [storage] already holds login data, `storage_failure` when a write
     *   or the read-back check fails, and `storage_unbound` before [initialize] has been called.
     */
    public suspend fun migrateStorage(storage: LoginStorage): LoginSession?

    /** Drops the storage binding without changing stored values. The in-memory session is cleared. */
    public suspend fun releaseStorage()
}

/** Failure returned by Supabase Auth or by the local OAuth callback validation. */
public class LoginException(
    public val errorCode: String,
    override val message: String,
    public val statusCode: Int? = null,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)
