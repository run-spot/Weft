package run.thespot.weft.core.game

import run.thespot.weft.core.DuplicateWeftPluginException
import run.thespot.weft.core.MissingWeftPluginException
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftContribution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class WeftGamePluginTest {
    @Test
    fun aPluginInstallsItsEngineUnderTheSharedGameType() {
        val weft = Weft {
            install(FakeGamePlugin) { title = "Configured" }
        }

        val engine = weft.get<WeftGameEngine>()

        assertEquals("fake", engine.id)
        assertEquals("Configured", engine.displayName)
        assertTrue(engine.createController().state.value is WeftGameState.Unsupported)
    }

    @Test
    fun aContributionInstallsTheEngine() {
        val contribution = WeftContribution { config -> config.install(FakeGamePlugin) }

        val engine = Weft(listOf(contribution)).get<WeftGameEngine>()

        assertSame(FakeGameEngine, engine)
    }

    @Test
    fun aSecondEngineCannotTakeTheSameSlot() {
        val failure = assertFailsWith<DuplicateWeftPluginException> {
            Weft {
                install(FakeGamePlugin)
                install(FakeGamePlugin)
            }
        }

        assertEquals(WeftGameEngine::class, failure.type)
    }

    @Test
    fun resolvingWithoutAnInstalledEngineFailsWithTheCoreError() {
        assertFailsWith<MissingWeftPluginException> { Weft { }.get<WeftGameEngine>() }
    }
}

private class FakeGameConfig {
    var title: String = "Fake"
}

private object FakeGamePlugin : WeftGamePlugin<FakeGameConfig>() {
    override val pluginName: String = "FakeGame"

    override fun prepare(block: FakeGameConfig.() -> Unit): WeftGameEngine {
        val config = FakeGameConfig().apply(block)
        return if (config.title == "Fake") {
            FakeGameEngine
        } else {
            object : WeftGameEngine by FakeGameEngine {
                override val displayName: String = config.title
            }
        }
    }
}

private object FakeGameEngine : WeftGameEngine {
    override val id: String = "fake"

    override val displayName: String = "Fake"

    override val renderer: WeftGameRenderer = { _, _ -> }

    override fun createController(): WeftGameController =
        WeftGameController(WeftGameState.Unsupported("Fake engine runs nothing."))
}
