package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `WeftNavController`: interceptors may refuse or redirect a request before the stack changes. */
class WeftNavInterceptorTest {
    private val home: NavKey = TestRoute("home")
    private val detail: NavKey = TestRoute("detail")
    private val settings: NavKey = TestRoute("settings")
    private val signIn: NavKey = TestRoute("sign_in")

    @Test
    fun aRequestWithoutInterceptorsIsUnchanged() {
        val controller = WeftNavController()
        controller.attach(mutableListOf(home))

        controller.push(detail)

        assertEquals(listOf(home, detail), controller.backStack.value)
        assertEquals(detail, controller.currentRoute)
        assertNull(controller.lastRefusal)
    }

    @Test
    fun lastRefusalStartsNull() {
        assertNull(WeftNavController().lastRefusal)
    }

    @Test
    fun refuseLeavesTheBackStackUnchangedAndRecordsTheReason() {
        val controller = WeftNavController(listOf(Recorder { _, _ -> WeftNavInterception.Refuse("vault_locked") }))
        controller.attach(mutableListOf(home))

        controller.push(detail)

        assertEquals(listOf(home), controller.backStack.value)
        assertEquals(1, controller.backStackSize())
        assertEquals(home, controller.currentRoute)
        assertEquals(
            WeftNavRefusal.Refused(detail, "vault_locked", WeftNavOrigin.Feature),
            controller.lastRefusal,
        )
    }

    @Test
    fun redirectAppliesTheReplacementAndRecordsIt() {
        val controller = WeftNavController(
            listOf(
                Recorder { route, _ ->
                    if (route == signIn) WeftNavInterception.Allow else WeftNavInterception.Redirect(signIn)
                },
            ),
        )
        controller.attach(mutableListOf(home))

        controller.push(detail, WeftNavOrigin.DeepLink)

        assertEquals(listOf(home, signIn), controller.backStack.value)
        assertEquals(signIn, controller.currentRoute)
        assertFalse(controller.backStack.value.contains(detail))
        assertEquals(
            WeftNavRefusal.Redirected(detail, signIn, WeftNavOrigin.DeepLink),
            controller.lastRefusal,
        )
    }

    @Test
    fun redirectUsesTheHostOriginForTheTarget() {
        val recorder = Recorder { route, _ ->
            if (route == detail) WeftNavInterception.Redirect(signIn) else WeftNavInterception.Allow
        }
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home))

        controller.push(detail)

        assertEquals(listOf(detail to WeftNavOrigin.Feature, signIn to WeftNavOrigin.Host), recorder.calls)
    }

    @Test
    fun redirectTargetIsCheckedByTheSameChain() {
        val recorder = Recorder { route, _ ->
            if (route == signIn) WeftNavInterception.Allow else WeftNavInterception.Redirect(signIn)
        }
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home))

        controller.push(detail)

        assertEquals(listOf(detail to WeftNavOrigin.Feature, signIn to WeftNavOrigin.Host), recorder.calls)
        assertEquals(listOf(home, signIn), controller.backStack.value)
        assertEquals(signIn, controller.currentRoute)
    }

    @Test
    fun redirectLoopStopsAtTheDepthLimit() {
        var hops = 0
        val recorder = Recorder { _, _ ->
            hops += 1
            WeftNavInterception.Redirect(TestRoute("hop-$hops"))
        }
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home))

        controller.push(detail)

        assertEquals(9, recorder.calls.size)
        assertEquals(listOf(home), controller.backStack.value)
        assertEquals(home, controller.currentRoute)
        val refusal = assertIs<WeftNavRefusal.Refused>(controller.lastRefusal)
        assertEquals("interceptor_loop", refusal.reason)
    }

    @Test
    fun interceptorsRunInOrderAndTheFirstVetoWins() {
        val recorder = Recorder()
        val controller = WeftNavController(
            listOf(WeftNavInterceptor { _, _ -> WeftNavInterception.Refuse("signed_out") }, recorder),
        )
        controller.attach(mutableListOf(home))

        controller.push(detail)

        assertTrue(recorder.calls.isEmpty())
        assertEquals(listOf(home), controller.backStack.value)
    }

    @Test
    fun originReachesTheInterceptor() {
        val recorder = Recorder()
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home))

        controller.push(detail, WeftNavOrigin.Push)

        assertEquals(WeftNavOrigin.Push, recorder.calls.single().second)
    }

    @Test
    fun pushDefaultsToTheFeatureOrigin() {
        val recorder = Recorder()
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home))

        controller.push(detail)

        assertEquals(WeftNavOrigin.Feature, recorder.calls.single().second)
    }

    @Test
    fun replaceAllDefaultsToTheFeatureOrigin() {
        val recorder = Recorder()
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home))

        controller.replaceAll(settings)

        assertEquals(WeftNavOrigin.Feature, recorder.calls.single().second)
    }

    @Test
    fun replaceCurrentDefaultsToTheFeatureOrigin() {
        val recorder = Recorder()
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home))

        controller.replaceCurrent(settings)

        assertEquals(WeftNavOrigin.Feature, recorder.calls.single().second)
    }

    @Test
    fun replaceAllHonoursARefusal() {
        val controller = WeftNavController(listOf(Recorder { _, _ -> WeftNavInterception.Refuse("feature_disabled") }))
        controller.attach(mutableListOf(home, detail))

        controller.replaceAll(settings)

        assertEquals(listOf(home, detail), controller.backStack.value)
        assertIs<WeftNavRefusal.Refused>(controller.lastRefusal)
    }

    @Test
    fun replaceAllHonoursARedirect() {
        val controller = WeftNavController(
            listOf(
                Recorder { route, _ ->
                    if (route == signIn) WeftNavInterception.Allow else WeftNavInterception.Redirect(signIn)
                },
            ),
        )
        controller.attach(mutableListOf(home, detail))

        controller.replaceAll(settings)

        assertEquals(listOf(signIn), controller.backStack.value)
        assertIs<WeftNavRefusal.Redirected>(controller.lastRefusal)
    }

    @Test
    fun replaceCurrentHonoursARefusal() {
        val controller = WeftNavController(listOf(Recorder { _, _ -> WeftNavInterception.Refuse("vault_locked") }))
        controller.attach(mutableListOf(home, detail))

        controller.replaceCurrent(settings)

        assertEquals(listOf(home, detail), controller.backStack.value)
        assertIs<WeftNavRefusal.Refused>(controller.lastRefusal)
    }

    @Test
    fun replaceCurrentHonoursARedirect() {
        val controller = WeftNavController(
            listOf(
                Recorder { route, _ ->
                    if (route == settings) WeftNavInterception.Allow else WeftNavInterception.Redirect(settings)
                },
            ),
        )
        controller.attach(mutableListOf(home, detail))

        controller.replaceCurrent(signIn)

        assertEquals(listOf(home, settings), controller.backStack.value)
        assertIs<WeftNavRefusal.Redirected>(controller.lastRefusal)
    }

    @Test
    fun popIsNotIntercepted() {
        val recorder = Recorder { _, _ -> WeftNavInterception.Refuse("vault_locked") }
        val controller = WeftNavController(listOf(recorder))
        controller.attach(mutableListOf(home, detail))

        assertTrue(controller.pop())

        assertEquals(listOf(home), controller.backStack.value)
        assertTrue(recorder.calls.isEmpty())
        assertNull(controller.lastRefusal)
    }

    @Test
    fun requestsBeforeAttachAreIgnoredBeforeInterceptorsRun() {
        val recorder = Recorder()
        val controller = WeftNavController(listOf(recorder))

        controller.push(detail)
        controller.replaceAll(settings)
        controller.replaceCurrent(home)

        assertTrue(recorder.calls.isEmpty())
        assertEquals(0, controller.backStackSize())
        assertNull(controller.currentRoute)
        assertNull(controller.lastRefusal)
    }

    @Test
    fun anAllowedRequestClearsThePreviousRefusal() {
        var answer: WeftNavInterception = WeftNavInterception.Refuse("vault_locked")
        val controller = WeftNavController(listOf(Recorder { _, _ -> answer }))
        controller.attach(mutableListOf(home))

        controller.push(detail)
        assertIs<WeftNavRefusal.Refused>(controller.lastRefusal)

        answer = WeftNavInterception.Allow
        controller.push(detail)

        assertNull(controller.lastRefusal)
        assertEquals(listOf(home, detail), controller.backStack.value)
    }

    @Test
    fun interceptorThrowsAndLeavesTheStackUnchanged() {
        val controller = WeftNavController(
            listOf(WeftNavInterceptor { _, _ -> error("signed out") }),
        )
        controller.attach(mutableListOf(home))

        assertFailsWith<IllegalStateException> { controller.push(detail) }

        assertEquals(listOf(home), controller.backStack.value)
        assertEquals(home, controller.currentRoute)
        assertNull(controller.lastRefusal)
    }

    @Test
    fun detachClearsTheRefusalRecord() {
        val controller = WeftNavController(listOf(Recorder { _, _ -> WeftNavInterception.Refuse("vault_locked") }))
        val backStack = mutableListOf(home)
        controller.attach(backStack)
        controller.push(detail)
        assertIs<WeftNavRefusal.Refused>(controller.lastRefusal)

        controller.detach(backStack)

        assertNull(controller.lastRefusal)
    }

    @Test
    fun detachOfAnotherHostKeepsTheRefusal() {
        val controller = WeftNavController(listOf(Recorder { _, _ -> WeftNavInterception.Refuse("vault_locked") }))
        val first = mutableListOf(home)
        val second = mutableListOf(settings)
        controller.attach(first)
        controller.attach(second)
        controller.push(detail)
        val refusal = controller.lastRefusal
        assertIs<WeftNavRefusal.Refused>(refusal)

        controller.detach(first)

        assertEquals(refusal, controller.lastRefusal)
        assertEquals(true, controller.attached.value)
    }

    /** Records every intercept call and answers with [answer]. */
    private class Recorder(
        private val answer: (NavKey, WeftNavOrigin) -> WeftNavInterception =
            { _, _ -> WeftNavInterception.Allow },
    ) : WeftNavInterceptor {
        val calls: MutableList<Pair<NavKey, WeftNavOrigin>> = mutableListOf()

        override fun intercept(route: NavKey, origin: WeftNavOrigin): WeftNavInterception {
            calls += route to origin
            return answer(route, origin)
        }
    }
}
