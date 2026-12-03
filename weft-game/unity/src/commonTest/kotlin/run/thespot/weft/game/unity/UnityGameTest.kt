package run.thespot.weft.game.unity

import run.thespot.weft.core.DuplicateWeftPluginException
import run.thespot.weft.core.Weft
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGamePlugin
import run.thespot.weft.game.unity.koin.UnityGameWeftContribution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class UnityGameTest {
    @Test
    fun thePluginInstallsTheEngineUnderTheSharedGameType() {
        val engine = Weft { install(UnityGame) }.get<WeftGameEngine>()

        assertEquals("unity", engine.id)
        assertEquals("Unity", engine.displayName)
        assertNotNull(engine.renderer)
    }

    @Test
    fun thePluginOccupiesTheSharedGameSlot() {
        val plugin: WeftGamePlugin<UnityGameConfig> = UnityGame

        assertEquals(WeftGameEngine::class, plugin.type)
        assertEquals("UnityGame", plugin.pluginName)
    }

    @Test
    fun theContributionInstallsUnity() {
        val engine = Weft(listOf(UnityGameWeftContribution())).get<WeftGameEngine>()

        assertEquals("unity", engine.id)
    }

    @Test
    fun aSecondGameEngineCannotTakeTheUnitySlot() {
        assertFailsWith<DuplicateWeftPluginException> {
            Weft {
                install(UnityGame)
                install(UnityGame)
            }
        }
    }
}
