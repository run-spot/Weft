package run.thespot.weft.webview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeftWebViewPoolTest {
    private class Handle

    private fun entry(key: String, log: MutableList<String>) = WeftPooledEntry(
        key = key,
        handle = Handle(),
        controller = RecordingController(),
        release = { log += "release:$key" },
    )

    @Test
    fun keepsEntriesInLeastRecentlyUsedOrder() {
        val log = mutableListOf<String>()
        val pool = WeftWebViewPool(maxEntries = 2)
        pool.put(entry("a", log))
        pool.put(entry("b", log))

        assertEquals(listOf("a", "b"), pool.keys())
        assertEquals(2, pool.size)
        assertTrue(log.isEmpty())
    }

    @Test
    fun evictsTheOldestEntryPastTheLimit() {
        val log = mutableListOf<String>()
        val pool = WeftWebViewPool(maxEntries = 2)
        pool.put(entry("a", log))
        pool.put(entry("b", log))
        pool.put(entry("c", log))

        assertEquals(listOf("b", "c"), pool.keys())
        assertEquals(listOf("release:a"), log)
    }

    @Test
    fun takingAnEntryRemovesItWithoutReleasing() {
        val log = mutableListOf<String>()
        val pool = WeftWebViewPool(maxEntries = 4)
        pool.put(entry("a", log))

        val taken = pool.take("a")
        assertEquals("a", taken?.key)
        assertEquals(0, pool.size)
        assertTrue(log.isEmpty())
        assertNull(pool.take("a"))
    }

    @Test
    fun evictReleasesOnlyTheNamedEntry() {
        val log = mutableListOf<String>()
        val pool = WeftWebViewPool(maxEntries = 4)
        pool.put(entry("a", log))
        pool.put(entry("b", log))

        pool.evict("a")
        assertEquals(listOf("b"), pool.keys())
        assertEquals(listOf("release:a"), log)
        pool.evict("missing")
        assertEquals(listOf("release:a"), log)
    }

    @Test
    fun clearReleasesEverything() {
        val log = mutableListOf<String>()
        val pool = WeftWebViewPool(maxEntries = 4)
        pool.put(entry("a", log))
        pool.put(entry("b", log))

        pool.clear()
        assertEquals(0, pool.size)
        assertEquals(listOf("release:a", "release:b"), log)
    }

    @Test
    fun replacingAKeyReleasesTheOldHandle() {
        val log = mutableListOf<String>()
        val pool = WeftWebViewPool(maxEntries = 4)
        pool.put(entry("a", log))
        pool.put(entry("a", log))

        assertEquals(listOf("a"), pool.keys())
        assertEquals(listOf("release:a"), log)
    }

    @Test
    fun theLimitMustBePositive() {
        assertTrue(runCatching { WeftWebViewPool(0) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun theSharedPoolKeepsFourByDefault() {
        val pool = WeftWebViewPool.shared
        assertEquals(4, pool.maxEntries)
        assertFalse(pool.maxEntries == 0)
    }

    @Test
    fun snapshotsAreBoundedAndTakenOnce() {
        WeftWebViewSnapshots.clear()
        repeat(10) { index ->
            WeftWebViewSnapshots.put("k$index", WeftWebViewSnapshot("test", byteArrayOf(index.toByte())))
        }
        assertEquals(8, WeftWebViewSnapshots.size())
        assertNull(WeftWebViewSnapshots.peek("k0"))

        val taken = WeftWebViewSnapshots.take("k9")
        assertTrue(taken?.payload?.contentEquals(byteArrayOf(9)) == true)
        assertNull(WeftWebViewSnapshots.take("k9"))
        WeftWebViewSnapshots.clear()
    }
}
