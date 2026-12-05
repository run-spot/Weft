package run.thespot.weft.game.bevy

import run.thespot.weft.core.DuplicateWeftPluginException
import run.thespot.weft.core.Weft
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGamePlugin
import run.thespot.weft.game.bevy.koin.BevyGameWeftContribution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BevyGameTest {
    @Test
    fun thePluginInstallsTheEngineUnderTheSharedGameType() {
        val engine = Weft { install(BevyGame) }.get<WeftGameEngine>()

        assertEquals("bevy", engine.id)
        assertEquals("Bevy", engine.displayName)
        assertNotNull(engine.renderer)
    }

    @Test
    fun thePluginOccupiesTheSharedGameSlot() {
        val plugin: WeftGamePlugin<BevyGameConfig> = BevyGame

        assertEquals(WeftGameEngine::class, plugin.type)
        assertEquals("BevyGame", plugin.pluginName)
    }

    @Test
    fun theContributionInstallsBevy() {
        val engine = Weft(listOf(BevyGameWeftContribution())).get<WeftGameEngine>()

        assertEquals("bevy", engine.id)
    }

    @Test
    fun aSecondGameEngineCannotTakeTheBevySlot() {
        assertFailsWith<DuplicateWeftPluginException> {
            Weft {
                install(BevyGame)
                install(BevyGame)
            }
        }
    }

    @Test
    fun theDefaultSceneConfigIsTheOrangeCubeAtOneTurnPerSecond() {
        assertEquals(
            """{"speed":1.0,"color":"#ff7a1a"}""",
            BevyGameConfig().sceneJson(),
        )
    }

    @Test
    fun theSceneSpeedIsClampedAndNeverNotANumber() {
        assertEquals("""{"speed":0.0,"color":"#ffffff"}""", buildSceneConfigJson(-4f, "#ffffff"))
        assertEquals("""{"speed":20.0,"color":"#ffffff"}""", buildSceneConfigJson(99f, "#ffffff"))
        assertEquals("""{"speed":1.0,"color":"#ffffff"}""", buildSceneConfigJson(Float.NaN, "#ffffff"))
        assertEquals("""{"speed":3.5,"color":"#ffffff"}""", buildSceneConfigJson(3.5f, "#ffffff"))
    }

    @Test
    fun aColourTheNativeParserRejectsFallsBackToTheDefault() {
        assertEquals("#ff7a1a", normalizeSceneColor("orange"))
        assertEquals("#ff7a1a", normalizeSceneColor("#ff7a"))
        assertEquals("#ff7a1a", normalizeSceneColor(""))
        assertEquals("#FF7A1A", normalizeSceneColor(" #FF7A1A "))
        assertEquals("0.2,0.5,0.9", normalizeSceneColor("0.2,0.5,0.9"))
        assertEquals("#ff7a1a", normalizeSceneColor("0.2,0.5"))
        assertEquals("#ff7a1a", normalizeSceneColor("0.2,0.5,1.9"))
    }

    @Test
    fun theConfigReachesTheSceneDocument() {
        val config = BevyGameConfig().apply {
            initialSpeed = 6f
            initialColor = "#40d0a0"
        }

        assertEquals("""{"speed":6.0,"color":"#40d0a0"}""", config.sceneJson())
    }

    @Test
    fun frameStatsStartUnreportedAndBecomeReported() {
        assertEquals(BevyFrameStats.Unreported, BevyRuntime.frameStats.value)
        assertTrue(!BevyRuntime.frameStats.value.hasReported)

        BevyRuntime.reportFrame(BevyFrameStats(framesPerSecond = 93.2f, frameCount = 640L))

        assertEquals(93.2f, BevyRuntime.frameStats.value.framesPerSecond)
        assertEquals(640L, BevyRuntime.frameStats.value.frameCount)
        assertTrue(BevyRuntime.frameStats.value.hasReported)
        BevyRuntime.reset()
        assertEquals(BevyFrameStats.Unreported, BevyRuntime.frameStats.value)
    }
}
