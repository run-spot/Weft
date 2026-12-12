package run.thespot.weft.audio.system

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import run.thespot.weft.core.DuplicateWeftPluginException
import run.thespot.weft.core.Weft
import run.thespot.weft.core.audio.WeftAudioBus
import run.thespot.weft.core.audio.WeftAudioEngine

class SystemAudioPluginTest {
    @Test
    fun thePluginInstallsAnEngineWithResolvedDefaultGains() {
        val weft = Weft {
            install(SystemAudio) {
                uiGain = Float.NaN
                musicGain = Float.NaN
            }
        }

        assertEquals(0.7f, weft.get<WeftAudioEngine>().busGain(WeftAudioBus.Music))
        assertEquals(1f, weft.get<WeftAudioEngine>().busGain(WeftAudioBus.Ui))
    }

    @Test
    fun aSecondAudioEngineFailsTheCoreDuplicatePluginCheck() {
        assertFailsWith<DuplicateWeftPluginException> {
            Weft {
                install(SystemAudio)
                install(SystemAudio)
            }
        }
    }
}
