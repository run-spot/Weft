package run.thespot.weft.audio.system

import kotlin.test.Test
import kotlin.test.assertEquals
import run.thespot.weft.core.audio.WeftAudioBus

class SystemAudioMixerTest {
    @Test
    fun reportsConfiguredBusGains() {
        val mixer = SystemAudioMixer(defaultGains().toMutableMap().apply { this[WeftAudioBus.Music] = 0.7f })

        assertEquals(0.7f, mixer.busGain(WeftAudioBus.Music))
        assertEquals(1f, mixer.busGain(WeftAudioBus.Sfx))
    }

    @Test
    fun deepestDuckWinsAndReleaseRestoresThePreviousLevel() {
        val mixer = SystemAudioMixer(defaultGains())
        val first = mixer.duck(WeftAudioBus.Music, 0.5f)
        val second = mixer.duck(WeftAudioBus.Music, 0.2f)

        assertEquals(0.2f, mixer.busGain(WeftAudioBus.Music))
        second.release(100)
        assertEquals(0.5f, mixer.busGain(WeftAudioBus.Music))
        first.release()
        assertEquals(1f, mixer.busGain(WeftAudioBus.Music))
    }

    @Test
    fun duckingOneBusLeavesTheOtherBusesAlone() {
        val mixer = SystemAudioMixer(defaultGains())

        mixer.duck(WeftAudioBus.Music, 0.25f)

        assertEquals(0.25f, mixer.busGain(WeftAudioBus.Music))
        assertEquals(1f, mixer.busGain(WeftAudioBus.Sfx))
        assertEquals(1f, mixer.busGain(WeftAudioBus.Ui))
        assertEquals(1f, mixer.busGain(WeftAudioBus.Voice))
    }

    @Test
    fun cueGainMultipliesTheEffectiveBusGain() {
        val mixer = SystemAudioMixer(defaultGains().toMutableMap().apply { this[WeftAudioBus.Sfx] = 0.5f })

        assertEquals(0.2f, mixer.gainOf(WeftAudioBus.Sfx, 0.4f))
    }

    @Test
    fun configurationClampsVoiceCountAndBusGains() {
        val config = SystemAudioConfig().apply {
            maxVoices = 100
            uiGain = -0.5f
            sfxGain = 1.5f
            musicGain = Float.NaN
        }

        assertEquals(64, config.resolvedMaxVoices())
        assertEquals(0f, config.resolvedBusGains().getValue(WeftAudioBus.Ui))
        assertEquals(1f, config.resolvedBusGains().getValue(WeftAudioBus.Sfx))
        assertEquals(0.7f, config.resolvedBusGains().getValue(WeftAudioBus.Music))
    }

    private fun defaultGains(): Map<WeftAudioBus, Float> =
        WeftAudioBus.entries.associateWith { 1f }
}
