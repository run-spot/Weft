package run.thespot.weft.core.audio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WeftAudioRecordingEngineTest {
    private val engine = WeftAudioRecordingEngine()
    private val tap = WeftAudioSource.Asset("audio/tap.ogg")
    private val engineLoop = WeftAudioSource.Asset("audio/engine_idle.ogg")

    @Test
    fun aPlayedCueIsRecordedAndStartsPlaying() {
        val handle = engine.play(WeftAudioCue.ui(tap))

        assertEquals(listOf(WeftAudioCue.ui(tap)), engine.playedCues)
        assertIs<WeftAudioPlaybackState.Playing>(handle.state.value)
    }

    @Test
    fun aLoopKeepsWhateverTheScreenMovesItTo() {
        val handle = engine.play(WeftAudioCue.loop(engineLoop))

        handle.update(WeftAudioParameters(gain = 0.4f, rate = 2.5f))

        assertEquals(listOf(WeftAudioParameters(gain = 0.4f, rate = 2.5f)), engine.handles.single().updates)
        assertIs<WeftAudioPlaybackState.Playing>(handle.state.value)
    }

    @Test
    fun aStoppedOneShotIgnoresLaterUpdates() {
        val handle = engine.play(WeftAudioCue.ui(tap))

        handle.stop()
        handle.update(WeftAudioParameters(gain = 0.5f))

        assertTrue(engine.handles.single().updates.isEmpty())
        assertIs<WeftAudioPlaybackState.Stopped>(handle.state.value)
        assertEquals(listOf(WeftAudioCue.ui(tap)), engine.stoppedCues)
    }

    @Test
    fun stoppingTwiceRecordsOneStop() {
        val handle = engine.play(WeftAudioCue(tap, bus = WeftAudioBus.Ui, fadeOutMillis = 120))

        handle.stop()
        handle.stop(fadeOutMillis = 40)

        assertEquals(listOf(120), engine.handles.single().stopFades)
        assertEquals(1, engine.stoppedCues.size)
    }

    @Test
    fun aDuckLowersTheBusAndTheDeepestDuckWins() {
        engine.setBusGain(WeftAudioBus.Music, 0.8f)

        val first = engine.duck(WeftAudioBus.Music, level = 0.5f)
        assertEquals(0.4f, engine.busGain(WeftAudioBus.Music))

        val second = engine.duck(WeftAudioBus.Music, level = 0.25f)
        assertEquals(0.2f, engine.busGain(WeftAudioBus.Music))

        second.release(fadeMillis = 200)
        assertEquals(0.4f, engine.busGain(WeftAudioBus.Music))
        assertEquals(200, engine.ducks[1].releaseFadeMillis)

        first.release()
        assertEquals(0.8f, engine.busGain(WeftAudioBus.Music))
        assertTrue(engine.ducks[0].released)
    }

    @Test
    fun anotherBusIsNotAffectedByADuck() {
        engine.duck(WeftAudioBus.Music, level = 0.2f)

        assertEquals(1f, engine.busGain(WeftAudioBus.Sfx))
        assertEquals(1f, engine.busGain(WeftAudioBus.Ui))
    }

    @Test
    fun aBusGainOutsideTheContractIsRejected() {
        assertFailsWith<IllegalArgumentException> { engine.setBusGain(WeftAudioBus.Sfx, 2f) }
        assertFailsWith<IllegalArgumentException> { engine.setBusGain(WeftAudioBus.Sfx, -1f) }
        assertFailsWith<IllegalArgumentException> { engine.duck(WeftAudioBus.Sfx, level = 1.5f) }
    }

    @Test
    fun suspendStopsLoopsAndResumeRestartsThem() {
        val loop = engine.play(WeftAudioCue.loop(engineLoop))
        val oneShot = engine.play(WeftAudioCue.ui(tap))

        engine.suspend(WeftAudioEngine.SUSPEND_REASON_FOCUS_LOST)

        assertEquals(
            WeftAudioState.Suspended(WeftAudioEngine.SUSPEND_REASON_FOCUS_LOST),
            engine.state.value,
        )
        assertEquals(listOf(WeftAudioEngine.SUSPEND_REASON_FOCUS_LOST), engine.suspendReasons)
        assertIs<WeftAudioPlaybackState.Preparing>(loop.state.value)
        assertIs<WeftAudioPlaybackState.Playing>(oneShot.state.value)

        engine.resume()

        assertEquals(WeftAudioState.Ready, engine.state.value)
        assertEquals(1, engine.resumeCount)
        assertIs<WeftAudioPlaybackState.Playing>(loop.state.value)
    }

    @Test
    fun aDisposedEngineFailsEveryLaterCue() {
        engine.dispose()

        val handle = engine.play(WeftAudioCue.ui(tap))

        assertTrue(engine.disposed)
        assertIs<WeftAudioState.Unavailable>(engine.state.value)
        val failure = assertIs<WeftAudioPlaybackState.Failed>(handle.state.value)
        assertTrue(failure.reason.contains("disposed"))
    }

    @Test
    fun theEngineKeepsEveryHandleForATestToInspect() {
        engine.play(WeftAudioCue.ui(tap))
        engine.play(WeftAudioCue.loop(engineLoop))

        assertEquals(2, engine.handles.size)
        assertFalse(engine.handles.first().cue.loop)
        assertTrue(engine.handles.last().cue.loop)
    }
}
