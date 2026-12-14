package run.thespot.weft.rive

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Records what the controller forwards, so a queued write can be asserted where it lands. */
private class RecordingBinding(
    private val onNumber: (String, Float) -> Unit = { _, _ -> },
    private val failOn: String? = null,
) : WeftRiveBinding {
    val calls = mutableListOf<String>()
    val observed = mutableListOf<String>()

    override fun play() {
        record("play")
    }

    override fun pause() {
        record("pause")
    }

    override fun reset() {
        record("reset")
    }

    override fun setBoolean(path: String, value: Boolean) {
        record("boolean:$path=$value")
    }

    override fun setNumber(path: String, value: Float) {
        record("number:$path=$value")
        onNumber(path, value)
    }

    override fun setString(path: String, value: String) {
        record("string:$path=$value")
    }

    override fun setEnum(path: String, value: String) {
        record("enum:$path=$value")
    }

    override fun fireTrigger(path: String) {
        record("trigger:$path")
    }

    override fun observeNumber(path: String) {
        observed += path
    }

    private fun record(call: String) {
        if (failOn != null && call.startsWith(failOn)) throw IllegalStateException("rejected $call")
        calls += call
    }
}

private fun controller(autoplay: Boolean = true): WeftRiveController = WeftRiveController(
    source = WeftRiveSource.Bytes("test", byteArrayOf(1, 2, 3)),
    artboard = null,
    stateMachine = "Main",
    initialState = WeftRiveState.Initializing,
    autoplay = autoplay,
)

@OptIn(ExperimentalCoroutinesApi::class)
class WeftRiveControllerTest {
    @Test
    fun writesBeforeAttachAreHeldAndFlushedInOrder() {
        val subject = controller()
        subject.setNumber("progress", 0.2f)
        subject.fireTrigger("celebrate")

        val binding = RecordingBinding()
        subject.attach(binding)

        assertEquals(listOf("number:progress=0.2", "trigger:celebrate"), binding.calls)
    }

    @Test
    fun aRepeatedWriteToTheSamePropertyKeepsOnlyItsNewestValue() {
        val subject = controller()
        subject.setNumber("progress", 0.2f)
        subject.setNumber("progress", 0.9f)

        val binding = RecordingBinding()
        subject.attach(binding)

        assertEquals(listOf("number:progress=0.9"), binding.calls)
    }

    @Test
    fun theQueueIsBounded() {
        val subject = controller()
        repeat(40) { index -> subject.setBoolean("flag$index", true) }

        val binding = RecordingBinding()
        subject.attach(binding)

        assertEquals(16, binding.calls.size)
        assertEquals("boolean:flag24=true", binding.calls.first())
        assertEquals("boolean:flag39=true", binding.calls.last())
    }

    @Test
    fun playAndPauseFollowThePlayingState() {
        val subject = controller(autoplay = false)
        assertEquals(false, subject.isPlaying.value)

        val binding = RecordingBinding()
        subject.attach(binding)
        subject.play()
        subject.pause()

        assertEquals(listOf("play", "pause"), binding.calls)
        assertEquals(false, subject.isPlaying.value)
    }

    @Test
    fun aNumberPathAskedBeforeAttachIsObservedOnAttach() = runTest {
        val subject = controller()
        val flow = subject.numberFlow("progress")

        val binding = RecordingBinding()
        subject.attach(binding)
        assertEquals(listOf("progress"), binding.observed)

        val collected = mutableListOf<Float>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            flow.collect { value -> collected += value }
        }
        subject.publishNumber("progress", 0.75f)

        assertEquals(listOf(0.75f), collected)
    }

    @Test
    fun aRejectedWriteBecomesAnErrorStateInsteadOfThrowing() {
        val subject = controller()
        subject.attach(RecordingBinding(failOn = "number"))

        subject.setNumber("progress", 1f)

        assertIs<WeftRiveState.Error>(subject.state.value)
    }

    @Test
    fun aFailedSurfaceAcceptsNoMorePlayback() {
        val subject = controller()
        subject.transitionTo(WeftRiveState.Unsupported("Desktop JVM has no Rive runtime."))

        subject.play()

        assertIs<WeftRiveState.Unsupported>(subject.state.value)
        assertEquals(true, subject.isPlaying.value)
    }

    @Test
    fun detachingReturnsAReadySurfaceToInitializing() {
        val subject = controller()
        subject.attach(RecordingBinding())
        subject.transitionTo(WeftRiveState.Ready)

        subject.detach()

        assertIs<WeftRiveState.Initializing>(subject.state.value)
    }

    @Test
    fun aSourceIsComparedByContent() {
        val first = WeftRiveSource.Bytes("a", byteArrayOf(1, 2, 3))
        val second = WeftRiveSource.Bytes("a", byteArrayOf(1, 2, 3))
        val other = WeftRiveSource.Bytes("a", byteArrayOf(9))

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        assertTrue(first != other)
    }

    @Test
    fun anErrorStateNeedsAMessage() {
        val failure = runCatching { WeftRiveState.Error(" ") }
        assertTrue(failure.isFailure)
    }

    @Test
    fun anErrorIsPublishedOnTheStateFlow() = runTest {
        val subject = controller()
        subject.transitionTo(WeftRiveState.Error("The Rive file could not be loaded."))

        assertEquals("The Rive file could not be loaded.", (subject.state.value as WeftRiveState.Error).message)
    }
}
