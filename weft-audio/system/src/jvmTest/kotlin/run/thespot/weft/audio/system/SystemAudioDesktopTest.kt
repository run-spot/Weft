package run.thespot.weft.audio.system

import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import run.thespot.weft.core.Weft
import run.thespot.weft.core.audio.WeftAudioCue
import run.thespot.weft.core.audio.WeftAudioEngine
import run.thespot.weft.core.audio.WeftAudioPlaybackState
import run.thespot.weft.core.audio.WeftAudioSource
import run.thespot.weft.core.audio.WeftAudioState

class SystemAudioDesktopTest {
    @Test
    fun desktopReportsUnavailableAndFailsAssetPlayback() {
        val engine = Weft { install(SystemAudio) }.get<WeftAudioEngine>()

        val unavailable = assertIs<WeftAudioState.Unavailable>(engine.state.value)
        assertTrue(unavailable.reason.contains("Desktop JVM"))
        val failure = assertIs<WeftAudioPlaybackState.Failed>(
            engine.play(WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.wav"))).state.value,
        )
        assertTrue(failure.reason.contains("Desktop JVM"))
    }
}
