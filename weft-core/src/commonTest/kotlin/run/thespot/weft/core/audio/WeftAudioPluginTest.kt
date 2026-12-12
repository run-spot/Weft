package run.thespot.weft.core.audio

import run.thespot.weft.core.DuplicateWeftPluginException
import run.thespot.weft.core.MissingWeftPluginException
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftContribution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class WeftAudioPluginTest {
    @Test
    fun aPluginInstallsItsEngineUnderTheSharedAudioType() {
        val weft = Weft {
            install(FakeAudioPlugin) { title = "Configured" }
        }

        val engine = weft.get<WeftAudioEngine>()

        assertEquals("fake", engine.id)
        assertEquals("Configured", engine.displayName)
        assertEquals(WeftAudioState.Ready, engine.state.value)
    }

    @Test
    fun aContributionInstallsTheEngine() {
        val contribution = WeftContribution { config -> config.install(FakeAudioPlugin) }

        val engine = Weft(listOf(contribution)).get<WeftAudioEngine>()

        assertSame(FakeAudioEngine, engine)
    }

    @Test
    fun aSecondEngineCannotTakeTheSameSlot() {
        val failure = assertFailsWith<DuplicateWeftPluginException> {
            Weft {
                install(FakeAudioPlugin)
                install(FakeAudioPlugin)
            }
        }

        assertEquals(WeftAudioEngine::class, failure.type)
    }

    @Test
    fun resolvingWithoutAnInstalledEngineFailsWithTheCoreError() {
        assertFailsWith<MissingWeftPluginException> { Weft { }.get<WeftAudioEngine>() }
    }

    @Test
    fun thePluginTypeIsTheCapabilityInterface() {
        assertEquals(WeftAudioEngine::class, FakeAudioPlugin.type)
    }

    @Test
    fun theRecordingPluginInstallsTheEngineATestKeeps() {
        val plugin = WeftAudioRecordingPlugin()

        val engine = Weft { install(plugin) }.get<WeftAudioEngine>()

        assertSame(plugin.recordingEngine, engine)
    }
}

private class FakeAudioConfig {
    var title: String = "Fake"
}

private object FakeAudioPlugin : WeftAudioPlugin<FakeAudioConfig>() {
    override val pluginName: String = "FakeAudio"

    override fun prepare(block: FakeAudioConfig.() -> Unit): WeftAudioEngine {
        val config = FakeAudioConfig().apply(block)
        return if (config.title == "Fake") {
            FakeAudioEngine
        } else {
            object : WeftAudioEngine by FakeAudioEngine {
                override val displayName: String = config.title
            }
        }
    }
}

private object FakeAudioEngine : WeftAudioEngine {
    override val id: String = "fake"

    override val displayName: String = "Fake"

    override val state: kotlinx.coroutines.flow.StateFlow<WeftAudioState> =
        kotlinx.coroutines.flow.MutableStateFlow<WeftAudioState>(WeftAudioState.Ready)

    override fun play(cue: WeftAudioCue): WeftAudioHandle =
        throw UnsupportedOperationException("The plugin test never plays a cue.")

    override fun busGain(bus: WeftAudioBus): Float = 1f

    override fun setBusGain(bus: WeftAudioBus, gain: Float): Unit = Unit

    override fun duck(bus: WeftAudioBus, level: Float): WeftAudioDuck =
        throw UnsupportedOperationException("The plugin test never ducks a bus.")

    override fun suspend(reason: String): Unit = Unit

    override fun resume(): Unit = Unit

    override fun dispose(): Unit = Unit
}
