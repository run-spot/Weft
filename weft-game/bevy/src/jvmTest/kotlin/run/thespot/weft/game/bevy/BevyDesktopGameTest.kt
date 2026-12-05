package run.thespot.weft.game.bevy

import run.thespot.weft.core.Weft
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGameState
import kotlin.test.Test
import kotlin.test.assertTrue

class BevyDesktopGameTest {
    @Test
    fun theDesktopControllerStartsUnsupportedWithAReasonNamingTheTarget() {
        val controller = Weft { install(BevyGame) }.get<WeftGameEngine>().createController()

        val state = controller.state.value
        assertTrue(state is WeftGameState.Unsupported, "expected Unsupported but was $state")
        assertTrue(
            (state as WeftGameState.Unsupported).reason.contains("Desktop JVM"),
            "the reason must name the target, but was ${state.reason}",
        )
        assertTrue(state.reason.contains("Android"), "the reason must name the supported target")
    }
}
