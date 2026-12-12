package run.thespot.weft.core.audio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeftAudioCueTest {
    private val tap = WeftAudioSource.Asset("audio/tap.ogg")

    @Test
    fun aCueStartsAsOneEffectOnTheEffectBus() {
        val cue = WeftAudioCue(tap)

        assertEquals(WeftAudioBus.Sfx, cue.bus)
        assertEquals(1f, cue.gain)
        assertEquals(1f, cue.rate)
        assertFalse(cue.loop)
        assertEquals(0, cue.fadeInMillis)
        assertEquals(0, cue.fadeOutMillis)
    }

    @Test
    fun theBusHelpersCarryTheIntentTheyName() {
        val ui = WeftAudioCue.ui(tap)
        val sfx = WeftAudioCue.sfx(tap)
        val music = WeftAudioCue.music(tap)
        val loop = WeftAudioCue.loop(tap)

        assertEquals(WeftAudioBus.Ui, ui.bus)
        assertFalse(ui.loop)
        assertEquals(WeftAudioBus.Sfx, sfx.bus)
        assertEquals(WeftAudioBus.Music, music.bus)
        assertTrue(music.loop)
        assertEquals(WeftAudioBus.Sfx, loop.bus)
        assertTrue(loop.loop)
    }

    @Test
    fun aGainOutsideTheContractIsRejected() {
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, gain = -0.1f) }
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, gain = WeftAudioCue.MAX_GAIN + 1f) }
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, gain = Float.NaN) }
    }

    @Test
    fun aRateOutsideTheContractIsRejected() {
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, rate = 0f) }
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, rate = WeftAudioCue.MAX_RATE * 2f) }
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, rate = Float.POSITIVE_INFINITY) }
    }

    @Test
    fun aNegativeFadeIsRejected() {
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, fadeInMillis = -1) }
        assertFailsWith<IllegalArgumentException> { WeftAudioCue(tap, fadeOutMillis = -1) }
    }

    @Test
    fun anAssetPathMustNotBeBlank() {
        assertFailsWith<IllegalArgumentException> { WeftAudioSource.Asset("  ") }
    }

    @Test
    fun aRemoteSourceNeedsAnHttpUrl() {
        assertEquals("https://cdn.example.com/a.ogg", WeftAudioSource.Remote("https://cdn.example.com/a.ogg").url)
        WeftAudioSource.Remote("http://cdn.example.com/a.ogg")

        assertFailsWith<IllegalArgumentException> { WeftAudioSource.Remote("file:///etc/passwd") }
        assertFailsWith<IllegalArgumentException> { WeftAudioSource.Remote("audio/tap.ogg") }
    }

    @Test
    fun parametersDefaultToTheRecordedLevelAndSpeed() {
        assertEquals(1f, WeftAudioParameters.Default.gain)
        assertEquals(1f, WeftAudioParameters.Default.rate)
    }

    @Test
    fun parametersShareTheCueLimits() {
        assertFailsWith<IllegalArgumentException> { WeftAudioParameters(gain = -0.5f) }
        assertFailsWith<IllegalArgumentException> { WeftAudioParameters(rate = WeftAudioCue.MAX_RATE + 1f) }
    }
}
