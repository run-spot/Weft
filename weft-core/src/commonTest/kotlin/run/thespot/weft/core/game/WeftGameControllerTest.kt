package run.thespot.weft.core.game

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeftGameControllerTest {
    @Test
    fun startsInInitializing() {
        val controller = WeftGameController()

        assertEquals(WeftGameState.Initializing, controller.state.value)
    }

    @Test
    fun attachingABridgeMovesAnInitializingControllerToLoading() {
        val controller = WeftGameController()
        val bridge = RecordingBridge()

        controller.attachBridge(bridge)

        assertEquals(WeftGameState.Loading(), controller.state.value)
    }

    @Test
    fun aControllerThatStartsUnsupportedKeepsItsStateWhenABridgeAttaches() {
        val controller = WeftGameController(WeftGameState.Unsupported("no runtime"))

        controller.attachBridge(RecordingBridge())

        assertEquals(WeftGameState.Unsupported("no runtime"), controller.state.value)
    }

    @Test
    fun messagesSentBeforeTheBridgeExistsAreFlushedInOrder() {
        val controller = WeftGameController()
        controller.sendMessage("Hud", "first", "1")
        controller.sendMessage("Hud", "second")

        val bridge = RecordingBridge()
        controller.attachBridge(bridge)

        assertEquals(
            listOf(
                WeftGameMessage("Hud", "first", "1"),
                WeftGameMessage("Hud", "second", ""),
            ),
            bridge.sent,
        )
    }

    @Test
    fun thePendingQueueKeepsTheNewestMessagesWhenItOverflows() {
        val controller = WeftGameController()
        repeat(20) { index -> controller.sendMessage("Hud", "tick-$index") }

        val bridge = RecordingBridge()
        controller.attachBridge(bridge)

        assertEquals(16, bridge.sent.size)
        assertEquals("tick-4", bridge.sent.first().method)
        assertEquals("tick-19", bridge.sent.last().method)
    }

    @Test
    fun aMessageReachesTheAttachedBridge() {
        val controller = WeftGameController()
        val bridge = RecordingBridge()
        controller.attachBridge(bridge)

        controller.sendMessage("Session", "start", """{"level":2}""")

        assertEquals(listOf(WeftGameMessage("Session", "start", """{"level":2}""")), bridge.sent)
    }

    @Test
    fun pauseAndResumeDriveTheBridgeOnlyFromTheRunningState() {
        val controller = WeftGameController()
        val bridge = RecordingBridge()
        controller.attachBridge(bridge)

        controller.pause()
        assertEquals(0, bridge.pauseCount)
        assertEquals(WeftGameState.Loading(), controller.state.value)

        controller.transitionTo(WeftGameState.Running)
        controller.pause()
        controller.resume()
        controller.resume()

        assertEquals(1, bridge.pauseCount)
        assertEquals(1, bridge.resumeCount)
        assertEquals(WeftGameState.Running, controller.state.value)
    }

    @Test
    fun aFailingBridgeBecomesAnErrorState() {
        val controller = WeftGameController()
        val bridge = RecordingBridge(failingMethod = "explode")
        controller.attachBridge(bridge)
        controller.transitionTo(WeftGameState.Running)

        controller.sendMessage("Session", "explode")

        assertTrue(controller.state.value is WeftGameState.Error)
        assertTrue((controller.state.value as WeftGameState.Error).message.contains("explode"))
    }

    @Test
    fun unloadDisposesTheBridgeAndEndsTheController() {
        val controller = WeftGameController()
        val bridge = RecordingBridge()
        controller.attachBridge(bridge)
        controller.sendMessage("Session", "pending")

        controller.unload()

        assertEquals(1, bridge.disposeCount)
        assertEquals(listOf(WeftGameMessage("Session", "pending")), bridge.sent)
        assertEquals(WeftGameState.Initializing, controller.state.value)
        assertFailsWith<WeftGameException> { controller.sendMessage("Session", "late") }
        assertFailsWith<WeftGameException> { controller.attachBridge(RecordingBridge()) }
        assertFalse(controller.receiveMessage("Session", "late"))
    }

    @Test
    fun unloadDropsMessagesThatWereNeverDelivered() {
        val controller = WeftGameController()
        controller.sendMessage("Session", "queued")

        controller.unload()

        assertFailsWith<WeftGameException> { controller.attachBridge(RecordingBridge()) }
        assertEquals(WeftGameState.Initializing, controller.state.value)
    }

    @Test
    fun unloadingTwiceDisposesTheBridgeOnce() {
        val controller = WeftGameController()
        val bridge = RecordingBridge()
        controller.attachBridge(bridge)

        controller.unload()
        controller.unload()

        assertEquals(1, bridge.disposeCount)
    }

    @Test
    fun inboundMessagesArePublishedToLateCollectors() = runTest {
        val controller = WeftGameController()

        controller.receiveMessage("Session", "score", "120")

        assertEquals(
            WeftGameMessage("Session", "score", "120"),
            controller.messages.first(),
        )
    }

    @Test
    fun transitionToRejectsTheInitializingStateAndCallsAfterUnload() {
        val controller = WeftGameController()

        assertFailsWith<WeftGameException> { controller.transitionTo(WeftGameState.Initializing) }

        controller.unload()

        assertFailsWith<WeftGameException> { controller.transitionTo(WeftGameState.Running) }
    }

    @Test
    fun loadingProgressIsValidated() {
        assertFailsWith<IllegalArgumentException> { WeftGameState.Loading(progress = 1.5f) }
        assertFailsWith<IllegalArgumentException> { WeftGameMessage(target = " ", method = "start") }
        assertFailsWith<IllegalArgumentException> { WeftGameState.Unsupported(reason = "") }
    }
}

private class RecordingBridge(
    private val failingMethod: String? = null,
) : WeftGameBridge {
    val sent: MutableList<WeftGameMessage> = mutableListOf()
    var pauseCount: Int = 0
    var resumeCount: Int = 0
    var disposeCount: Int = 0

    override fun send(message: WeftGameMessage) {
        if (message.method == failingMethod) {
            throw WeftGameException("The engine rejected ${message.method}.")
        }
        sent += message
    }

    override fun pause() {
        pauseCount++
    }

    override fun resume() {
        resumeCount++
    }

    override fun dispose() {
        disposeCount++
    }
}
