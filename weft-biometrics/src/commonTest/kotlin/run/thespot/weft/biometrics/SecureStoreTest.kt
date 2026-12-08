package run.thespot.weft.biometrics

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class SecureStoreTest {
    @Test
    fun inMemoryStoreKeepsAndOverwritesValues() = runTest {
        val store = InMemorySecureStore()
        store.put("session", byteArrayOf(1, 2, 3))
        assertContentEquals(byteArrayOf(1, 2, 3), store.get("session"))

        store.put("session", byteArrayOf(9))
        assertContentEquals(byteArrayOf(9), store.get("session"))
    }

    @Test
    fun inMemoryStoreIsExplicitlyNotPersistent() = runTest {
        val store = InMemorySecureStore("test")
        assertFalse(store.isPersistent)
        assertEquals("test", store.name)
        assertEquals(SecureStoreState.Available, store.state())
    }

    @Test
    fun missingKeysReadAsNullAndRemovalIsIdempotent() = runTest {
        val store = InMemorySecureStore()
        assertNull(store.get("absent"))
        store.remove("absent")
        assertNull(store.get("absent"))
    }

    @Test
    fun clearDropsEveryValue() = runTest {
        val store = InMemorySecureStore()
        store.put("one", byteArrayOf(1))
        store.put("two", byteArrayOf(2))
        store.clear()
        assertNull(store.get("one"))
        assertNull(store.get("two"))
    }

    @Test
    fun storedValuesAreCopiedOnTheWayInAndOut() = runTest {
        val store = InMemorySecureStore()
        val written = byteArrayOf(4, 5)
        store.put("value", written)
        written[0] = 0
        val firstRead = store.get("value")!!
        assertEquals(4, firstRead[0])
        firstRead[1] = 0
        assertEquals(5, store.get("value")!![1])
    }

    @Test
    fun unusableKeysAreRejected() = runTest {
        val store = InMemorySecureStore()
        assertFailsWith<IllegalArgumentException> { store.put(" ", byteArrayOf(1)) }
        assertFailsWith<IllegalArgumentException> { store.get("a".repeat(201)) }
        assertFailsWith<IllegalArgumentException> { store.put("line\nbreak", byteArrayOf(1)) }
    }

    @Test
    fun unsupportedStoreRefusesReadsAndWrites() = runTest {
        val store = UnsupportedSecureStore("web")
        assertEquals(SecureStoreState.Unsupported, store.state())
        assertFalse(store.isPersistent)
        val failure = assertFailsWith<BiometricException> { store.put("key", byteArrayOf(1)) }
        assertEquals(BiometricFailureReason.Unsupported, failure.reason)
        // A read, a removal, and a clear must fail too: answering "nothing stored" would look
        // like a signed-out user and let an adapter believe the session was gone.
        assertFailsWith<BiometricException> { store.get("key") }
        assertFailsWith<BiometricException> { store.remove("key") }
        assertFailsWith<BiometricException> { store.clear() }
    }

    @Test
    fun hexadecimalHelpersRoundTripAndRejectMalformedText() {
        val bytes = byteArrayOf(0x00, 0x01, 0x7F, 0xFF.toByte())
        assertEquals("00017fff", bytes.toHex())
        assertContentEquals(bytes, "00017fff".hexToBytes())
        assertContentEquals(bytes, "00017FFF".hexToBytes())
        assertNull("00017ff".hexToBytes())
        assertNull("00gg".hexToBytes())
    }
}
