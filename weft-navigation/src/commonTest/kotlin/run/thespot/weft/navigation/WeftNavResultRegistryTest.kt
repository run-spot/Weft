package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** `WeftNavResultRegistry`: buffering, single-shot consumption, cancellation, and `popWithResult`. */
@OptIn(ExperimentalCoroutinesApi::class)
class WeftNavResultRegistryTest {
    private val registry = WeftNavResultRegistry()
    private val home: NavKey = TestRoute("home")
    private val detail: NavKey = TestRoute("detail")

    private data class Picked(val id: String)

    @Test
    fun deliverBeforeAwaitIsBuffered() = runTest {
        val token = registry.newToken()

        assertTrue(registry.deliver(token, "v"))
        assertEquals(WeftNavResult.Value("v"), registry.await(token, String::class))
    }

    @Test
    fun awaitBeforeDeliverResumesWithTheValue() = runTest {
        val token = registry.newToken()
        val waiter = async { registry.await(token, String::class) }
        advanceUntilIdle()

        assertTrue(registry.deliver(token, "v"))
        advanceUntilIdle()

        assertEquals(WeftNavResult.Value("v"), waiter.await())
    }

    @Test
    fun unknownTokenIsCancelledImmediately() = runTest {
        val result = registry.await("weft-nav-result-missing-1", String::class)

        assertEquals(WeftNavResult.Cancelled, result)
        assertEquals(0L, currentTime)
    }

    @Test
    fun secondDeliverIsRefusedAndKeepsTheFirstValue() = runTest {
        val token = registry.newToken()

        assertTrue(registry.deliver(token, "first"))
        assertFalse(registry.deliver(token, "second"))
        assertEquals(WeftNavResult.Value("first"), registry.await(token, String::class))
    }

    @Test
    fun aSecondAwaiterSeesAlreadyConsumed() = runTest {
        val token = registry.newToken()
        val first = async { registry.await(token, String::class) }
        val second = async { registry.await(token, String::class) }
        advanceUntilIdle()

        assertTrue(registry.deliver(token, "v"))
        advanceUntilIdle()

        val results = listOf(first.await(), second.await())
        assertEquals(1, results.count { it == WeftNavResult.Value("v") })
        assertEquals(1, results.count { it == WeftNavResult.Failed("already_consumed") })
    }

    @Test
    fun aConsumedTokenIsCancelledForLaterCallers() = runTest {
        val token = registry.newToken()
        assertTrue(registry.deliver(token, "v"))
        assertEquals(WeftNavResult.Value("v"), registry.await(token, String::class))

        assertEquals(WeftNavResult.Cancelled, registry.await(token, String::class))
    }

    @Test
    fun cancelReleasesAPendingAwait() = runTest {
        val token = registry.newToken()
        val waiter = async { registry.await(token, String::class) }
        advanceUntilIdle()

        registry.cancel(token)
        advanceUntilIdle()

        assertEquals(WeftNavResult.Cancelled, waiter.await())
    }

    @Test
    fun cancelDoesNotOverrideADeliveredValue() = runTest {
        val token = registry.newToken()
        assertTrue(registry.deliver(token, "v"))

        registry.cancel(token)

        assertEquals(WeftNavResult.Value("v"), registry.await(token, String::class))
    }

    @Test
    fun cancelIsIdempotent() = runTest {
        val token = registry.newToken()

        registry.cancel(token)
        registry.cancel(token)

        assertEquals(WeftNavResult.Cancelled, registry.await(token, String::class))
    }

    @Test
    fun deliverToACancelledTokenIsRefused() = runTest {
        val token = registry.newToken()
        registry.cancel(token)

        assertFalse(registry.deliver(token, "v"))
    }

    @Test
    fun timeoutReportsTimedOutAndLeavesTheRequestOpen() = runTest {
        val token = registry.newToken()

        assertEquals(WeftNavResult.TimedOut(50L), registry.await(token, String::class, 50L))
        assertTrue(registry.deliver(token, "v"))
        assertEquals(WeftNavResult.Value("v"), registry.await(token, String::class))
    }

    @Test
    fun timeoutOnAnUnknownTokenIsCancelledNotTimedOut() = runTest {
        val result = registry.await("weft-nav-result-missing-2", String::class, 50L)

        assertEquals(WeftNavResult.Cancelled, result)
        assertEquals(0L, currentTime)
    }

    @Test
    fun nonPositiveTimeoutIsRejected() = runTest {
        val token = registry.newToken()

        assertFailsWith<IllegalArgumentException> { registry.await(token, String::class, 0L) }
        assertFailsWith<IllegalArgumentException> { registry.await(token, String::class, -1L) }
    }

    @Test
    fun typeMismatchFailsAndSpendsTheToken() = runTest {
        val token = registry.newToken()
        assertTrue(registry.deliver(token, 42))

        assertEquals(WeftNavResult.Failed("type_mismatch"), registry.await(token, String::class))
        assertEquals(WeftNavResult.Cancelled, registry.await(token, String::class))
    }

    @Test
    fun anyTypeAcceptsEveryValue() = runTest {
        val token = registry.newToken()
        assertTrue(registry.deliver(token, "v"))

        assertEquals(WeftNavResult.Value("v"), registry.await(token, Any::class))
    }

    @Test
    fun cancelAllReleasesEveryWaiter() = runTest {
        val firstToken = registry.newToken()
        val secondToken = registry.newToken()
        val thirdToken = registry.newToken()
        val first = async { registry.await(firstToken, String::class) }
        val second = async { registry.await(secondToken, String::class) }
        advanceUntilIdle()

        registry.cancelAll()
        advanceUntilIdle()

        assertEquals(WeftNavResult.Cancelled, first.await())
        assertEquals(WeftNavResult.Cancelled, second.await())
        assertIs<WeftNavResult.Cancelled>(registry.await(thirdToken, String::class))

        val fresh = registry.newToken()
        assertTrue(registry.deliver(fresh, "ok"))
        assertEquals(WeftNavResult.Value("ok"), registry.await(fresh, String::class))
    }

    @Test
    fun cancellingTheAwaiterDoesNotSpendTheToken() = runTest {
        val token = registry.newToken()
        val cancelled = launch { registry.await(token, String::class) }
        advanceUntilIdle()

        cancelled.cancel()
        advanceUntilIdle()

        val waiter = async { registry.await(token, String::class) }
        advanceUntilIdle()
        assertTrue(registry.deliver(token, "v"))
        advanceUntilIdle()

        assertEquals(WeftNavResult.Value("v"), waiter.await())
    }

    @Test
    fun tokensAreUniqueWithinARegistry() {
        val tokens = List(1_000) { registry.newToken() }

        assertEquals(1_000, tokens.toSet().size)
    }

    @Test
    fun tokensDoNotCollideAcrossRegistries() {
        val other = WeftNavResultRegistry()
        val mine = List(100) { registry.newToken() }
        val theirs = List(100) { other.newToken() }

        assertTrue(mine.toSet().intersect(theirs.toSet()).isEmpty())
        assertTrue(instanceIdOf(mine.first()) != instanceIdOf(theirs.first()))
    }

    @Test
    fun popWithResultDeliversAndPopsOnce() = runTest {
        val controller = WeftNavController()
        controller.attach(mutableListOf(home, detail))
        val token = registry.newToken()
        val waiter = async { registry.await(token, Picked::class) }
        advanceUntilIdle()

        assertTrue(controller.popWithResult(registry, token, Picked("42")))
        advanceUntilIdle()

        assertEquals(listOf(home), controller.backStack.value)
        assertEquals(home, controller.currentRoute)
        assertEquals(WeftNavResult.Value(Picked("42")), waiter.await())
    }

    @Test
    fun staleTokenDoesNotPop() = runTest {
        val controller = WeftNavController()
        controller.attach(mutableListOf(home, detail))

        assertFalse(controller.popWithResult(registry, "weft-nav-result-stale-1", Picked("42")))

        assertEquals(listOf(home, detail), controller.backStack.value)
        assertEquals(detail, controller.currentRoute)
    }

    @Test
    fun popWithResultWithoutARouteToPopStillDelivers() = runTest {
        val rooted = WeftNavController()
        rooted.attach(mutableListOf(home))
        val rootedToken = registry.newToken()

        assertFalse(rooted.popWithResult(registry, rootedToken, "v"))
        assertEquals(listOf(home), rooted.backStack.value)
        assertFalse(registry.deliver(rootedToken, "again"))

        val detached = WeftNavController()
        val detachedToken = registry.newToken()

        assertFalse(detached.popWithResult(registry, detachedToken, "v"))
        assertFalse(registry.deliver(detachedToken, "again"))
    }

    /** The per-registry prefix in front of the counter, e.g. `weft-nav-result-<12 hex>`. */
    private fun instanceIdOf(token: String): String =
        token.removePrefix("weft-nav-result-").substringBeforeLast('-')
}
