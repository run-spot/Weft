package run.thespot.weft.webview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeftWebViewNavigatorTest {
    @Test
    fun commandsBeforeAViewExistsAreKeptAndReplayedOnBind() {
        val navigator = WeftWebViewNavigator()
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)

        navigator.loadUrl("https://example.com/one")
        assertEquals(emptyList(), controller.calls)

        navigator.bind(state)
        assertEquals(listOf("loadUrl:https://example.com/one"), controller.calls)
    }

    @Test
    fun onlyTheNewestPendingLoadSurvives() {
        val navigator = WeftWebViewNavigator()
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)

        navigator.loadUrl("https://example.com/one")
        navigator.loadUrl("https://example.com/two")
        navigator.loadUrl("https://example.com/three")
        navigator.bind(state)

        assertEquals(listOf("loadUrl:https://example.com/three"), controller.calls)
    }

    @Test
    fun everyCommandReachesABoundView() {
        val navigator = WeftWebViewNavigator()
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)
        navigator.bind(state)

        navigator.reload()
        navigator.stopLoading()
        navigator.navigateBack()
        navigator.navigateForward()
        navigator.postUrl("https://example.com/form", "a=1".encodeToByteArray())
        navigator.loadHtml("<p>hi</p>", baseUrl = "https://example.com")
        navigator.evaluateJavaScript("1 + 1") { result, error ->
            assertEquals("ok", result)
            assertNull(error)
        }

        assertEquals(
            listOf(
                "reload",
                "stop",
                "back",
                "forward",
                "postUrl:https://example.com/form",
                "loadHtml:https://example.com",
                "evaluate:1 + 1",
            ),
            controller.calls,
        )
        assertEquals("a=1", controller.posted)
        assertEquals("<p>hi</p>", controller.html)
    }

    @Test
    fun aCommandAfterUnbindWaitsForTheNextBind() {
        val navigator = WeftWebViewNavigator()
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)
        navigator.bind(state)
        navigator.unbind(state)

        navigator.reload()
        assertEquals(emptyList(), controller.calls)

        navigator.bind(state)
        assertEquals(listOf("reload"), controller.calls)
    }

    @Test
    fun bindingTwiceDoesNotReplayCommands() {
        val navigator = WeftWebViewNavigator()
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)

        navigator.bind(state)
        navigator.reload()
        navigator.bind(state)
        assertEquals(listOf("reload"), controller.calls)
    }

    @Test
    fun stateQueuesUntilAControllerAttaches() {
        val state = testState()
        val navigator = WeftWebViewNavigator()
        navigator.bind(state)
        navigator.loadUrl("https://example.com/early")

        val controller = RecordingController()
        state.attachController(controller)
        assertEquals(listOf("loadUrl:https://example.com/early"), controller.calls)
    }

    @Test
    fun unlimitedPendingLoadsAreCollapsedEvenMixedWithOtherCommands() {
        val navigator = WeftWebViewNavigator()
        navigator.loadUrl("https://example.com/one")
        navigator.reload()
        navigator.loadUrl("https://example.com/two")

        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)
        navigator.bind(state)

        assertTrue(controller.calls.contains("reload"))
        assertEquals(1, controller.calls.count { it.startsWith("loadUrl:") })
        assertEquals("loadUrl:https://example.com/two", controller.calls.last())
    }
}
