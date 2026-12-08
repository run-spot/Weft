package run.thespot.weft.share

import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import run.thespot.weft.navigation.WeftNavOrigin

@OptIn(ExperimentalCoroutinesApi::class)
class WeftDeepLinkHandlerTest {
    private class FakeHost : WeftDeepLinkHost {
        private val mutableAttached = MutableStateFlow(false)
        override val attached: StateFlow<Boolean> = mutableAttached
        override var currentRoute: NavKey? = null
            private set
        private var size: Int = 0
        val depth: Int get() = size
        val pushed: MutableList<NavKey> = mutableListOf()
        val origins: MutableList<WeftNavOrigin> = mutableListOf()
        var replaced: NavKey? = null
        var replacedOrigin: WeftNavOrigin? = null

        /** Stands in for an interceptor: a redirect target, a refusal, or neither. */
        var redirectTo: NavKey? = null
        var refuseReason: String? = null
        var notApplied: Boolean = false

        override suspend fun awaitAttached(timeoutMillis: Long): Boolean =
            withTimeoutOrNull(timeoutMillis) { attached.first { it } } ?: false

        override fun push(route: NavKey, origin: WeftNavOrigin): WeftDeepLinkNavOutcome {
            origins += origin
            if (notApplied) return WeftDeepLinkNavOutcome.NotApplied
            val refused = refuseReason
            if (refused != null) return WeftDeepLinkNavOutcome.Refused(refused)
            val redirect = redirectTo
            if (redirect != null) {
                pushed += redirect
                size += 1
                currentRoute = redirect
                return WeftDeepLinkNavOutcome.Redirected(redirect)
            }
            pushed += route
            size += 1
            currentRoute = route
            return WeftDeepLinkNavOutcome.Applied
        }

        override fun replaceAll(route: NavKey, origin: WeftNavOrigin): WeftDeepLinkNavOutcome {
            replacedOrigin = origin
            if (notApplied) return WeftDeepLinkNavOutcome.NotApplied
            val refused = refuseReason
            if (refused != null) return WeftDeepLinkNavOutcome.Refused(refused)
            val redirect = redirectTo
            if (redirect != null) {
                replaced = redirect
                size = 1
                currentRoute = redirect
                return WeftDeepLinkNavOutcome.Redirected(redirect)
            }
            replaced = route
            size = 1
            currentRoute = route
            return WeftDeepLinkNavOutcome.Applied
        }

        fun attachHost(root: NavKey) {
            size = 1
            currentRoute = root
            mutableAttached.value = true
        }

        /** Attaches with an empty back stack, as a custom host without a root route can. */
        fun attachEmpty() {
            size = 0
            currentRoute = null
            mutableAttached.value = true
        }
    }

    private class MutableGuard(
        var decision: WeftDeepLinkGuardDecision = WeftDeepLinkGuardDecision.Allow,
    ) : WeftDeepLinkGuard {
        var calls: Int = 0

        override suspend fun check(route: NavKey, link: WeftLink): WeftDeepLinkGuardDecision {
            calls += 1
            return decision
        }
    }

    private fun resolver(): WeftDeepLinkResolver = WeftDeepLinkResolver(
        entries = listOf(RecordDeepLinks()),
        config = WeftDeepLinkConfig(httpsHosts = setOf("weft.runthespot.com")),
    )

    private fun config(timeout: Long = 1_000L): WeftDeepLinkConfig =
        WeftDeepLinkConfig(httpsHosts = setOf("weft.runthespot.com"), hostReadyTimeoutMillis = timeout)

    /** A scope that runs a handler's work inline, so a test observes the final state deterministically. */
    private fun TestScope.directScope(): CoroutineScope =
        CoroutineScope(UnconfinedTestDispatcher(testScheduler))

    @Test
    fun aReadyHostNavigatesImmediately() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        assertEquals(listOf<NavKey>(RecordRoute("42")), host.pushed)
        assertTrue(handler.state.value is WeftDeepLinkState.Handled, "was ${handler.state.value}")
    }

    @Test
    fun aLinkBeforeTheHostIsPendingNotDropped() = runTest {
        val host = FakeHost()
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        val pending = handler.state.value
        assertTrue(pending is WeftDeepLinkState.Pending, "was $pending")
        assertEquals(WeftDeepLinkPendingCause.HostNotReady, pending.cause)
        assertEquals(emptyList<NavKey>(), host.pushed)
    }

    @Test
    fun thePumpAppliesAPendingLinkWhenTheHostAttaches() = runTest {
        val host = FakeHost()
        val scope = directScope()
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), scope)
        handler.attach(scope)

        handler.handle("weft://record/42")
        advanceTimeBy(1L)
        host.attachHost(RecordRoute("root"))
        // Less than one tick of the old 25 ms poll: the attach signal, not a poll, opens the link.
        advanceTimeBy(2L)

        assertEquals(listOf<NavKey>(RecordRoute("42")), host.pushed)
        assertTrue(handler.state.value is WeftDeepLinkState.Handled, "was ${handler.state.value}")
    }

    @Test
    fun anAttachedHostWithAnEmptyStackOpensTheLink() = runTest {
        val host = FakeHost()
        val scope = directScope()
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), scope)
        handler.attach(scope)

        host.attachEmpty()
        handler.handle("weft://record/42")
        advanceUntilIdle()

        assertEquals(listOf<NavKey>(RecordRoute("42")), host.pushed)
        assertTrue(handler.state.value is WeftDeepLinkState.Handled, "was ${handler.state.value}")
    }

    @Test
    fun aHostThatAttachesAfterTheTimeoutLeavesThePendingForResume() = runTest {
        val host = FakeHost()
        val scope = directScope()
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(timeout = 100L), scope)
        handler.attach(scope)

        handler.handle("weft://record/42")
        advanceTimeBy(400L)
        host.attachHost(RecordRoute("root"))
        advanceTimeBy(400L)

        assertTrue(handler.state.value is WeftDeepLinkState.Pending, "was ${handler.state.value}")
        assertEquals(emptyList<NavKey>(), host.pushed)

        handler.resume()
        advanceUntilIdle()

        assertEquals(listOf<NavKey>(RecordRoute("42")), host.pushed)
        assertTrue(handler.state.value is WeftDeepLinkState.Handled, "was ${handler.state.value}")
    }

    @Test
    fun aHeldLinkWaitsForResume() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val guard = MutableGuard(WeftDeepLinkGuardDecision.Hold("signed out"))
        val handler = WeftDeepLinkHandler(resolver(), host, listOf(guard), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        val pending = handler.state.value
        assertTrue(pending is WeftDeepLinkState.Pending, "was $pending")
        assertEquals(WeftDeepLinkPendingCause.GuardHeld, pending.cause)
        assertEquals(emptyList<NavKey>(), host.pushed)

        guard.decision = WeftDeepLinkGuardDecision.Allow
        handler.resume()
        advanceUntilIdle()

        assertEquals(listOf<NavKey>(RecordRoute("42")), host.pushed)
        assertTrue(handler.state.value is WeftDeepLinkState.Handled, "was ${handler.state.value}")
        assertEquals(2, guard.calls)
    }

    @Test
    fun aBlockedLinkIsDroppedAndNeverRetried() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val guard = MutableGuard(WeftDeepLinkGuardDecision.Block("deleted record"))
        val handler = WeftDeepLinkHandler(resolver(), host, listOf(guard), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        val dropped = handler.state.value
        assertTrue(dropped is WeftDeepLinkState.Dropped, "was $dropped")
        assertEquals(WeftDeepLinkDropReason.Blocked, dropped.reason)
        assertEquals(emptyList<NavKey>(), host.pushed)

        handler.resume()
        advanceUntilIdle()

        assertEquals(emptyList<NavKey>(), host.pushed)
    }

    @Test
    fun aRouteThatIsAlreadyVisibleIsNotPushedTwice() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("42")) }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        val dropped = handler.state.value
        assertTrue(dropped is WeftDeepLinkState.Dropped, "was $dropped")
        assertEquals(WeftDeepLinkDropReason.AlreadyVisible, dropped.reason)
        assertEquals(emptyList<NavKey>(), host.pushed)
    }

    @Test
    fun anUnhandledLinkKeepsTheAppWhereItIs() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("https://example.com/record/42")
        advanceUntilIdle()

        val dropped = handler.state.value
        assertTrue(dropped is WeftDeepLinkState.Dropped, "was $dropped")
        assertEquals(WeftDeepLinkDropReason.Unhandled, dropped.reason)
        assertEquals("NotALink", dropped.detail)
    }

    @Test
    fun aMalformedLinkIsDroppedWithoutCrashing() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("record/42")
        advanceUntilIdle()

        val dropped = handler.state.value
        assertTrue(dropped is WeftDeepLinkState.Dropped, "was $dropped")
        assertEquals(WeftDeepLinkDropReason.MalformedLink, dropped.reason)
    }

    @Test
    fun resumingWithNothingPendingDoesNothing() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.resume()
        advanceUntilIdle()

        assertEquals(WeftDeepLinkState.Idle, handler.state.value)
        assertEquals(emptyList<NavKey>(), host.pushed)
    }

    @Test
    fun discardingAPendingLinkForgetsIt() = runTest {
        val host = FakeHost()
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()
        handler.discardPending()
        handler.resume()
        advanceUntilIdle()

        assertEquals(WeftDeepLinkState.Idle, handler.state.value)
        assertEquals(emptyList<NavKey>(), host.pushed)
    }

    @Test
    fun theLastLinkWins() = runTest {
        val host = FakeHost()
        val scope = directScope()
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), scope)
        handler.attach(scope)

        handler.handle("weft://record/1")
        handler.handle("weft://record/2")

        val pending = handler.state.value
        assertTrue(pending is WeftDeepLinkState.Pending, "was $pending")

        host.attachHost(RecordRoute("root"))
        advanceTimeBy(100L)
        advanceUntilIdle()

        assertEquals(listOf<NavKey>(RecordRoute("2")), host.pushed)
        assertTrue(handler.state.value is WeftDeepLinkState.Handled, "was ${handler.state.value}")
    }

    @Test
    fun aReplaceRootLinkClearsTheStack() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val entry = object : WeftDeepLinkEntry {
            override val deepLinks: List<WeftDeepLink<out NavKey>> = listOf(
                weftDeepLink<RecordRoute>(
                    pattern = WeftLinkPattern(
                        scheme = "weft",
                        host = "reset",
                        path = listOf(WeftLinkSegment.Parameter("id")),
                    ),
                    mode = WeftDeepLinkMode.ReplaceRoot,
                ) { parameters -> parameters.string("id")?.let(::RecordRoute) },
            )
        }
        val handler = WeftDeepLinkHandler(
            WeftDeepLinkResolver(listOf(entry)),
            host,
            emptyList(),
            config(),
            directScope(),
        )

        handler.handle("weft://reset/9")
        advanceUntilIdle()

        assertEquals(RecordRoute("9"), host.replaced)
        assertEquals(1, host.depth)
        assertEquals(WeftNavOrigin.DeepLink, host.replacedOrigin)
    }

    @Test
    fun aLinkReachesTheControllerAsTheDeepLinkOrigin() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        assertEquals(listOf(WeftNavOrigin.DeepLink), host.origins)
    }

    @Test
    fun aRefusedRouteIsDroppedAsBlocked() = runTest {
        val host = FakeHost().apply {
            attachHost(RecordRoute("root"))
            refuseReason = "vault_locked"
        }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        val state = handler.state.value
        assertTrue(state is WeftDeepLinkState.Dropped, "was $state")
        assertEquals(WeftDeepLinkDropReason.Blocked, state.reason)
        assertTrue("vault_locked" in state.detail, "was ${state.detail}")
        assertEquals(emptyList<NavKey>(), host.pushed)
    }

    @Test
    fun aRedirectedRouteIsHandledOnTheRedirectTarget() = runTest {
        val host = FakeHost().apply {
            attachHost(RecordRoute("root"))
            redirectTo = RecordRoute("sign_in")
        }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        val state = handler.state.value
        assertTrue(state is WeftDeepLinkState.Handled, "was $state")
        assertEquals(RecordRoute("sign_in"), state.route)
        assertEquals(listOf<NavKey>(RecordRoute("sign_in")), host.pushed)
    }

    @Test
    fun aRequestThatNeverReachedTheControllerStaysPending() = runTest {
        val host = FakeHost().apply {
            attachHost(RecordRoute("root"))
            notApplied = true
        }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handle("weft://record/42")
        advanceUntilIdle()

        val state = handler.state.value
        assertTrue(state is WeftDeepLinkState.Pending, "was $state")
        assertEquals(WeftDeepLinkPendingCause.HostNotReady, state.cause)
        assertEquals(emptyList<NavKey>(), host.pushed)
    }

    @Test
    fun aPushRouteNavigatesTheSameWayAsALink() = runTest {
        val host = FakeHost().apply { attachHost(RecordRoute("root")) }
        val handler = WeftDeepLinkHandler(resolver(), host, emptyList(), config(), directScope())

        handler.handlePush("/record/42")
        advanceUntilIdle()

        assertEquals(listOf<NavKey>(RecordRoute("42")), host.pushed)
        assertTrue(handler.state.value is WeftDeepLinkState.Handled, "was ${handler.state.value}")
    }
}
