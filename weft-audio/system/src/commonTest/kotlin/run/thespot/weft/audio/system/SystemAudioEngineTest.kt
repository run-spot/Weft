package run.thespot.weft.audio.system

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import run.thespot.weft.core.audio.WeftAudioBus
import run.thespot.weft.core.audio.WeftAudioCue
import run.thespot.weft.core.audio.WeftAudioEngine
import run.thespot.weft.core.audio.WeftAudioParameters
import run.thespot.weft.core.audio.WeftAudioPlaybackState
import run.thespot.weft.core.audio.WeftAudioSource
import run.thespot.weft.core.audio.WeftAudioState

class SystemAudioEngineTest {
    private val tap = WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg"))
    private val loop = WeftAudioCue.loop(WeftAudioSource.Asset("audio/engine.ogg"))

    @Test
    fun aPlayedCueOpensAtTheCueGainTimesItsBusGain() {
        val backend = FakeAudioBackend()
        val engine = engine(backend)
        engine.setBusGain(WeftAudioBus.Ui, 0.5f)
        val cue = WeftAudioCue(
            source = tap.source,
            bus = WeftAudioBus.Ui,
            gain = 0.4f,
            rate = 1.5f,
        )

        val handle = engine.play(cue)

        assertEquals(0.2f, backend.opens.single().gain)
        assertEquals(1.5f, backend.opens.single().voice.rates.last())
        assertIs<WeftAudioPlaybackState.Preparing>(handle.state.value)
        backend.opens.single().onStarted()
        assertIs<WeftAudioPlaybackState.Playing>(handle.state.value)
    }

    @Test
    fun loopUpdatesReachTheVoiceAndAStoppedHandleIgnoresLaterUpdates() {
        val backend = FakeAudioBackend()
        val handle = engine(backend).play(loop)
        val voice = backend.opens.single().voice
        backend.opens.single().onStarted()

        handle.update(WeftAudioParameters(gain = 0.4f, rate = 2.5f))
        assertEquals(0.4f, voice.gains.last())
        assertEquals(2.5f, voice.rates.last())

        handle.stop()
        val updateCount = voice.gains.size
        handle.update(WeftAudioParameters(gain = 0.8f, rate = 3f))

        assertEquals(updateCount, voice.gains.size)
        assertEquals(1, voice.stopCount)
        assertIs<WeftAudioPlaybackState.Stopped>(handle.state.value)
    }

    @Test
    fun stopWithFadeStopsThePlatformVoiceOnce() {
        val backend = FakeAudioBackend()
        val handle = engine(backend).play(tap)
        val voice = backend.opens.single().voice

        handle.stop(fadeOutMillis = 180)
        handle.stop(fadeOutMillis = 20)

        assertEquals(1, voice.stopCount)
    }

    @Test
    fun busChangesAndDucksUpdateOnlyVoicesOnThatBus() {
        val backend = FakeAudioBackend()
        val engine = engine(backend)
        val music = engine.play(WeftAudioCue.music(WeftAudioSource.Asset("audio/music.ogg")))
        val sfx = engine.play(WeftAudioCue.sfx(WeftAudioSource.Asset("audio/hit.ogg")))
        val musicVoice = backend.opens[0].voice
        val sfxVoice = backend.opens[1].voice

        engine.setBusGain(WeftAudioBus.Music, 0.5f)
        assertEquals(0.5f, musicVoice.gains.last())
        assertEquals(1f, sfxVoice.gains.last())

        val duck = engine.duck(WeftAudioBus.Music, 0.2f)
        assertEquals(0.1f, musicVoice.gains.last())
        assertEquals(1f, sfxVoice.gains.last())

        duck.release()
        assertEquals(0.5f, musicVoice.gains.last())
        assertEquals(WeftAudioPlaybackState.Preparing, music.state.value)
        assertEquals(WeftAudioPlaybackState.Preparing, sfx.state.value)
    }

    @Test
    fun remoteCuesFailBecauseThisLeafOnlyPlaysPackagedAssets() {
        val engine = engine(FakeAudioBackend())

        val handle = engine.play(WeftAudioCue(WeftAudioSource.Remote("https://example.test/audio.ogg")))

        val failure = assertIs<WeftAudioPlaybackState.Failed>(handle.state.value)
        assertTrue(failure.reason.contains("packaged assets"))
        assertTrue(failure.reason.contains("streams"))
    }

    @Test
    fun suspendStopsVoicesAndResumeReopensLoopsButNotOneShots() {
        val backend = FakeAudioBackend()
        val engine = engine(backend)
        val loopHandle = engine.play(loop)
        val oneShotHandle = engine.play(tap)
        backend.opens.forEach { it.onStarted() }

        engine.suspend("test")
        assertEquals(WeftAudioState.Suspended("test"), engine.state.value)
        assertEquals(1, backend.opens[0].voice.stopCount)
        assertEquals(1, backend.opens[1].voice.stopCount)
        assertIs<WeftAudioPlaybackState.Preparing>(loopHandle.state.value)
        assertIs<WeftAudioPlaybackState.Stopped>(oneShotHandle.state.value)

        val suspendedOneShot = engine.play(tap)
        val failure = assertIs<WeftAudioPlaybackState.Failed>(suspendedOneShot.state.value)
        assertTrue(failure.reason.contains("suspended (test)"))

        engine.resume()
        assertEquals(WeftAudioState.Ready, engine.state.value)
        assertEquals(3, backend.opens.size)
        backend.opens.last().onStarted()
        assertIs<WeftAudioPlaybackState.Playing>(loopHandle.state.value)
    }

    @Test
    fun backendLifecycleEventsSuspendAndResumeTheEngine() {
        val backend = FakeAudioBackend()
        val engine = engine(backend, SystemAudioConfig().apply { autoSuspendOnBackground = true })
        backend.host.onInterrupted("focus lost")
        assertEquals(WeftAudioState.Suspended("focus lost"), engine.state.value)

        backend.host.onReturnedToForeground()
        assertEquals(WeftAudioState.Ready, engine.state.value)
        backend.host.onWentToBackground()
        assertEquals(WeftAudioState.Suspended(WeftAudioEngine.SUSPEND_REASON_APP), engine.state.value)
        backend.host.onReturnedToForeground()
        assertEquals(WeftAudioState.Ready, engine.state.value)
    }

    @Test
    fun disposeStopsVoicesDisposesBackendOnceAndFailsLaterCues() {
        val backend = FakeAudioBackend()
        val engine = engine(backend)
        val handle = engine.play(tap)
        val voice = backend.opens.single().voice

        engine.dispose()
        engine.dispose()
        val later = engine.play(tap)

        assertEquals(1, voice.stopCount)
        assertEquals(1, backend.disposeCount)
        assertEquals(WeftAudioState.Unavailable("The audio engine was disposed."), engine.state.value)
        assertIs<WeftAudioPlaybackState.Stopped>(handle.state.value)
        assertTrue(assertIs<WeftAudioPlaybackState.Failed>(later.state.value).reason.contains("disposed"))
    }

    @Test
    fun aMissingBackendReportsUnavailableAndFailsEachCue() {
        val engine = SystemAudioEngine(SystemAudioConfig(), backend = null)

        assertIs<WeftAudioState.Unavailable>(engine.state.value)
        assertIs<WeftAudioPlaybackState.Failed>(engine.play(tap).state.value)
        assertIs<WeftAudioPlaybackState.Failed>(engine.play(loop).state.value)
    }

    @Test
    fun invalidBusGainsAndDuckLevelsAreRejected() {
        val engine = engine(FakeAudioBackend())

        assertFailsWith<IllegalArgumentException> { engine.setBusGain(WeftAudioBus.Sfx, Float.NaN) }
        assertFailsWith<IllegalArgumentException> { engine.setBusGain(WeftAudioBus.Sfx, 1.1f) }
        assertFailsWith<IllegalArgumentException> { engine.duck(WeftAudioBus.Music, -0.1f) }
    }

    private fun engine(
        backend: FakeAudioBackend,
        config: SystemAudioConfig = SystemAudioConfig(),
    ): SystemAudioEngine = SystemAudioEngine(config, backend)
}

private class FakeAudioBackend : AudioBackend {
    lateinit var host: AudioBackendHost
    val opens = mutableListOf<OpenCall>()
    var disposeCount: Int = 0
        private set

    override fun attach(host: AudioBackendHost) {
        this.host = host
    }

    override fun open(
        cue: WeftAudioCue,
        gain: Float,
        onStarted: () -> Unit,
        onFailed: (String) -> Unit,
    ): AudioVoice {
        val voice = FakeAudioVoice()
        opens += OpenCall(cue, gain, onStarted, onFailed, voice)
        voice.setGain(gain)
        voice.setRate(cue.rate)
        return voice
    }

    override fun dispose() {
        disposeCount += 1
    }
}

private data class OpenCall(
    val cue: WeftAudioCue,
    val gain: Float,
    val onStarted: () -> Unit,
    val onFailed: (String) -> Unit,
    val voice: FakeAudioVoice,
)

private class FakeAudioVoice : AudioVoice {
    val gains = mutableListOf<Float>()
    val rates = mutableListOf<Float>()
    var stopCount: Int = 0
        private set

    override fun setGain(gain: Float) {
        gains += gain
    }

    override fun setRate(rate: Float) {
        rates += rate
    }

    override fun stop() {
        stopCount += 1
    }
}
