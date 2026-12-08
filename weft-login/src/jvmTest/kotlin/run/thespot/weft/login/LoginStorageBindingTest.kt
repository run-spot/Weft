package run.thespot.weft.login

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import run.thespot.weft.core.Weft

/**
 * The storage binding, the reported availability, and the migration contract of
 * `StatefulLoginPlugin`, driven through the real Supabase client with a fake store.
 */
class LoginStorageBindingTest {
    @Test
    fun availabilityStartsAvailableBeforeInitialize() {
        assertEquals(LoginStorageAvailability.Available, newClient().storageAvailability.value)
    }

    @Test
    fun sameInstanceReinitializeReloadsSession(): Unit = runBlocking {
        val client = newClient()
        val storage = FakeStatefulStorage("store", mapOf(LOGIN_SESSION_KEY to sessionJson()))

        val first = client.initialize(storage)
        val second = client.initialize(storage)

        assertEquals("access-token", first?.accessToken)
        assertEquals("access-token", second?.accessToken)
        assertEquals(listOf("store:get:$LOGIN_SESSION_KEY", "store:get:$LOGIN_SESSION_KEY"), storage.events)
    }

    @Test
    fun anotherInstanceInitializeStillThrows(): Unit = runBlocking {
        val client = newClient()
        client.initialize(FakeStatefulStorage("first"))

        assertFailsWith<IllegalStateException> {
            client.initialize(FakeStatefulStorage("second"))
        }
    }

    @Test
    fun lockedStoreInitializeReturnsNullWithoutThrowing(): Unit = runBlocking {
        val client = newClient()
        val storage = FakeStatefulStorage(
            name = "locked",
            initial = mapOf(LOGIN_SESSION_KEY to sessionJson()),
            state = LoginStorageAvailability.Locked,
        )
        storage.readFailure = LoginException("storage_locked", "The device is locked.")

        val restored = client.initialize(storage)

        assertNull(restored)
        assertEquals(LoginStorageAvailability.Locked, client.storageAvailability.value)
    }

    @Test
    fun unsupportedStoreInitializeReportsUnsupported(): Unit = runBlocking {
        val client = newClient()
        val storage = FakeStatefulStorage("unsupported", state = LoginStorageAvailability.Unsupported)
        storage.readFailure = IllegalStateException("No storage provider.")

        val restored = client.initialize(storage)

        assertNull(restored)
        assertEquals(LoginStorageAvailability.Unsupported, client.storageAvailability.value)
    }

    @Test
    fun corruptSessionJsonKeepsTheDecodeError(): Unit = runBlocking {
        val client = newClient()
        val storage = FakeStatefulStorage("corrupt", mapOf(LOGIN_SESSION_KEY to "{not-json"))

        val failure = assertFailsWith<LoginException> { client.initialize(storage) }

        assertEquals("invalid_response", failure.errorCode)
        assertEquals(LoginStorageAvailability.Available, client.storageAvailability.value)
    }

    @Test
    fun refreshSessionMapsLockedToLoginExceptionAndKeepsSession(): Unit = runBlocking {
        val client = newClient()
        val storage = FakeStatefulStorage("store", mapOf(LOGIN_SESSION_KEY to sessionJson()))
        client.initialize(storage)
        storage.state = LoginStorageAvailability.Locked

        val failure = assertFailsWith<LoginException> { client.refreshSession() }

        assertEquals("storage_locked", failure.errorCode)
        assertNull(failure.statusCode)
        assertEquals("access-token", client.session.value?.accessToken)
    }

    @Test
    fun refreshSessionMapsOtherStorageFailure(): Unit = runBlocking {
        val client = newClient()
        val storage = FakeStatefulStorage("store")
        storage.readFailure = IllegalStateException("The store refused the read.")
        client.initialize(storage)

        val failure = assertFailsWith<LoginException> { client.refreshSession() }

        assertEquals("storage_failure", failure.errorCode)
        assertNull(failure.statusCode)
    }

    @Test
    fun signOutWrapsStorageFailureButClearsMemorySession(): Unit = runBlocking {
        val client = newClient()
        val storage = FakeStatefulStorage("store")
        storage.readFailure = IllegalStateException("The store refused the read.")
        client.initialize(storage)

        val failure = assertFailsWith<LoginException> { client.signOut() }

        assertEquals("storage_failure", failure.errorCode)
        assertNull(client.session.value)
    }

    @Test
    fun migrateCopiesEveryStoredKeyAndVerifiesTheCopy(): Unit = runBlocking {
        val log = mutableListOf<String>()
        val client = newClient()
        val old = FakeStatefulStorage("old", fullStore(), log = log)
        val target = FakeStatefulStorage("target", log = log)
        client.initialize(old)

        val migrated = client.migrateStorage(target)

        assertEquals("access-token", migrated?.accessToken)
        LOGIN_STORAGE_KEYS.forEach { key ->
            assertEquals(fullStore()[key], target.values[key], key)
        }
        assertEquals(LOGIN_STORAGE_KEYS.toSet(), target.putCalls.toSet())
        LOGIN_STORAGE_KEYS.forEach { key ->
            val putIndex = log.indexOf("target:put:$key")
            val readBackIndex = log.lastIndexOf("target:get:$key")
            assertTrue(putIndex in 0 until readBackIndex, "read-back for $key must follow its write")
        }
    }

    @Test
    fun migrateClearsTheOldStoreOnlyAfterVerification(): Unit = runBlocking {
        val log = mutableListOf<String>()
        val client = newClient()
        val old = FakeStatefulStorage("old", fullStore(), log = log)
        val target = FakeStatefulStorage("target", log = log)
        client.initialize(old)

        client.migrateStorage(target)

        val lastReadBack = log.indexOfLast { it.startsWith("target:get:") }
        val firstRemoval = log.indexOfFirst { it.startsWith("old:remove:") }
        assertTrue(lastReadBack >= 0, "the copy is verified")
        assertTrue(firstRemoval > lastReadBack, "nothing leaves the old store before the copy is read back")
        assertEquals(LOGIN_STORAGE_KEYS, old.removeCalls)
    }

    @Test
    fun migrateLeavesTheOldStoreIntactWhenTheTargetWriteFails(): Unit = runBlocking {
        val client = newClient()
        val old = FakeStatefulStorage("old", fullStore())
        val target = FakeStatefulStorage("target")
        target.writeFailureAt = 2
        client.initialize(old)

        val failure = assertFailsWith<LoginException> { client.migrateStorage(target) }

        assertEquals("storage_failure", failure.errorCode)
        assertEquals(fullStore(), old.values)
        assertTrue(old.removeCalls.isEmpty())
        assertTrue(target.values.isEmpty(), "the first written key is rolled back")
        assertEquals("access-token", client.session.value?.accessToken)
        client.beginOAuthSignIn("google")
        assertTrue(old.values[LOGIN_PKCE_VERIFIER_KEY] != "pkce-verifier", "the old store stays bound")
        assertNull(target.values[LOGIN_PKCE_VERIFIER_KEY])
    }

    @Test
    fun migrateRefusesWhenTheOldStoreIsLockedAndDeletesNothing(): Unit = runBlocking {
        val client = newClient()
        val old = FakeStatefulStorage("old", fullStore())
        client.initialize(old)
        old.state = LoginStorageAvailability.Locked

        val failure = assertFailsWith<LoginException> { client.migrateStorage(FakeStatefulStorage("target")) }

        assertEquals("storage_locked", failure.errorCode)
        assertTrue(old.removeCalls.isEmpty())
        assertEquals(fullStore(), old.values)
    }

    @Test
    fun migrateRejectsANonEmptyTarget(): Unit = runBlocking {
        val client = newClient()
        val old = FakeStatefulStorage("old", fullStore())
        val target = FakeStatefulStorage("target", mapOf(LOGIN_SESSION_KEY to sessionJson("another-token")))
        client.initialize(old)

        val failure = assertFailsWith<LoginException> { client.migrateStorage(target) }

        assertEquals("storage_conflict", failure.errorCode)
        assertEquals(sessionJson("another-token"), target.values[LOGIN_SESSION_KEY])
        assertTrue(target.putCalls.isEmpty())
        assertEquals(fullStore(), old.values)
    }

    @Test
    fun migrateRestoresTheOldKeysWhenClearingFails(): Unit = runBlocking {
        val client = newClient()
        val old = FakeStatefulStorage("old", fullStore())
        val target = FakeStatefulStorage("target")
        old.removeFailureAt = 3
        client.initialize(old)

        val failure = assertFailsWith<LoginException> { client.migrateStorage(target) }

        assertEquals("storage_failure", failure.errorCode)
        assertEquals(fullStore(), old.values, "the keys removed before the failure are restored")
        assertEquals(3, old.removeCalls.size)
        client.beginOAuthSignIn("google")
        assertTrue(old.values[LOGIN_PKCE_VERIFIER_KEY] != "pkce-verifier", "the old store stays bound")
    }

    @Test
    fun migrateRebindsSoTheNextInitializeReadsTheNewStore(): Unit = runBlocking {
        val client = newClient()
        val old = FakeStatefulStorage("old", fullStore())
        val target = FakeStatefulStorage("target")
        client.initialize(old)
        client.migrateStorage(target)
        client.releaseStorage()

        val restored = newClient().initialize(target)

        assertEquals("access-token", restored?.accessToken)
    }

    @Test
    fun migrateWithAnEmptyOldStoreJustBinds(): Unit = runBlocking {
        val client = newClient()
        val old = FakeStatefulStorage("old")
        val target = FakeStatefulStorage("target")
        client.initialize(old)

        val migrated = client.migrateStorage(target)

        assertNull(migrated)
        assertTrue(target.putCalls.isEmpty())
        assertTrue(target.removeCalls.isEmpty())
        client.beginOAuthSignIn("google")
        assertNotNull(target.values[LOGIN_PKCE_VERIFIER_KEY], "later writes go to the new store")
        assertNull(old.values[LOGIN_PKCE_VERIFIER_KEY])
    }

    @Test
    fun plainLoginPluginImplementationCompiles(): Unit = runBlocking {
        val plugin: LoginPlugin = PlainLoginPlugin()
        plugin.initialize(FakeStatefulStorage("plain"))

        assertNull(plugin.session.value)
        plugin.signOut()
    }

    @Test
    fun statefulPluginIsResolvedByCastNotByRegistryKey() {
        val weft = Weft {
            install(WeftLogin) {
                supabaseUrl = "https://example.supabase.co"
                publishableKey = "sb_publishable_test"
                redirectUri = "myapp://auth/callback"
            }
        }

        val login = weft.get<LoginPlugin>()
        assertNotNull(login as? StatefulLoginPlugin)
        assertNull(weft.getOrNull<StatefulLoginPlugin>())
    }

    private fun newClient(): SupabaseLoginClient = WeftLogin.prepare {
        supabaseUrl = "https://example.supabase.co"
        publishableKey = "sb_publishable_test"
        redirectUri = "myapp://auth/callback"
    } as SupabaseLoginClient

    private fun fullStore(): Map<String, String> = mapOf(
        LOGIN_SESSION_KEY to sessionJson(),
        LOGIN_PKCE_VERIFIER_KEY to "pkce-verifier",
        LOGIN_RESTORE_PASSKEY_ID_KEY to "passkey-id",
        LOGIN_RESTORE_PASSKEY_OWNER_KEY to "user-1",
    )

    private fun sessionJson(accessToken: String = "access-token"): String =
        """{"access_token":"$accessToken","refresh_token":"refresh-token","expires_at":1900000000,""" +
            """"user":{"id":"user-1","email":"user@example.com","user_metadata":{}}}"""
}

/** A store that records every call and can fail at a chosen step. */
private class FakeStatefulStorage(
    private val name: String,
    initial: Map<String, String> = emptyMap(),
    var state: LoginStorageAvailability = LoginStorageAvailability.Available,
    private val log: MutableList<String> = mutableListOf(),
) : StatefulLoginStorage {
    val values: MutableMap<String, String> = initial.toMutableMap()
    val events: List<String> get() = log.filter { it.startsWith("$name:") }

    /** Thrown by every read when set. */
    var readFailure: Throwable? = null

    /** 1-based write call that throws. */
    var writeFailureAt: Int = 0

    /** 1-based removal call that throws. */
    var removeFailureAt: Int = 0

    val putCalls: List<String> get() = calls("put")
    val getCalls: List<String> get() = calls("get")
    val removeCalls: List<String> get() = calls("remove")

    override suspend fun availability(): LoginStorageAvailability = state

    override suspend fun get(key: String): String? {
        readFailure?.let { throw it }
        log += "$name:get:$key"
        return values[key]
    }

    override suspend fun put(key: String, value: String) {
        log += "$name:put:$key"
        if (writeFailureAt > 0 && putCalls.size == writeFailureAt) {
            throw IllegalStateException("The fake store refused write number $writeFailureAt.")
        }
        values[key] = value
    }

    override suspend fun remove(key: String) {
        log += "$name:remove:$key"
        if (removeFailureAt > 0 && removeCalls.size == removeFailureAt) {
            throw IllegalStateException("The fake store refused removal number $removeFailureAt.")
        }
        values.remove(key)
    }

    private fun calls(kind: String): List<String> = events
        .filter { it.startsWith("$name:$kind:") }
        .map { it.removePrefix("$name:$kind:") }
}

/** A plugin that implements exactly the six `LoginPlugin` members and nothing else. */
private class PlainLoginPlugin : LoginPlugin {
    private val mutableSession = MutableStateFlow<LoginSession?>(null)

    override val session: StateFlow<LoginSession?> = mutableSession

    /** Kept to the six public members: adding one to `LoginPlugin` makes this file fail to compile. */
    override suspend fun initialize(storage: LoginStorage): LoginSession? {
        storage.get(LOGIN_SESSION_KEY)
        return null
    }

    override suspend fun beginOAuthSignIn(
        provider: String,
        scopes: List<String>,
    ): LoginAuthorizationRequest = LoginAuthorizationRequest("https://example.test/authorize", "myapp://callback")

    override suspend fun completeOAuthSignIn(callbackUrl: String): LoginSession =
        throw LoginException("unsupported", "This test plugin does not sign in.")

    override suspend fun refreshSession(): LoginSession? = null

    override suspend fun signOut() {
        mutableSession.value = null
    }
}
