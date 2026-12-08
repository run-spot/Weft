package run.thespot.weft.biometrics

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/**
 * The contract between an application-owned `LoginStorage` adapter and `SecureStore`.
 *
 * The keys and the prefix are the ones an app uses when it keeps Weft login data in a secure store,
 * so the same shape keeps working when the adapter lives in the app instead of this library.
 */
class SecureStoreLoginKeyTest {
    private val loginKeys = listOf(
        "session",
        "oauth.pkce.verifier",
        "android.restore.passkey.id",
        "android.restore.passkey.owner",
    )
    private val prefix = "weft.login."

    @Test
    fun loginKeysRoundTripThroughASecureStore() = runTest {
        val store = InMemorySecureStore("login-contract")

        loginKeys.forEachIndexed { index, key -> store.put(prefix + key, ByteArray(1) { index.toByte() }) }
        loginKeys.forEachIndexed { index, key ->
            assertContentEquals(ByteArray(1) { index.toByte() }, store.get(prefix + key), key)
        }

        loginKeys.forEach { key -> store.remove(prefix + key) }
        loginKeys.forEach { key -> assertNull(store.get(prefix + key), key) }
    }

    @Test
    fun utf8PayloadsSurviveTheRoundTrip() = runTest {
        val store = InMemorySecureStore("login-contract")
        val sessionJson = """{"access_token":"token","user":{"user_metadata":{"name":"Zoë Müller 🗺️"}}}"""

        store.put(prefix + "session", sessionJson.encodeToByteArray())

        assertEquals(sessionJson, store.get(prefix + "session")?.decodeToString())
    }

    @Test
    fun keysOverTwoHundredCharactersAreRejected() = runTest {
        val store = InMemorySecureStore("login-contract")

        assertFailsWith<IllegalArgumentException> {
            store.put(prefix + "s".repeat(201), byteArrayOf(1))
        }
    }
}
