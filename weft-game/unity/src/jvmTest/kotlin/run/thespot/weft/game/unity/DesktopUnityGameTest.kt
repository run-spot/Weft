package run.thespot.weft.game.unity

import run.thespot.weft.core.Weft
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGameState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DesktopUnityGameTest {
    @Test
    fun theDesktopControllerReportsUnsupportedInsteadOfFailing() {
        val controller = Weft { install(UnityGame) }.get<WeftGameEngine>().createController()

        val state = controller.state.value
        val unsupported = assertIs<WeftGameState.Unsupported>(state)
        assertTrue(unsupported.reason.contains("Desktop"), unsupported.reason)
    }

    @Test
    fun theUnsupportedControllerStillAcceptsMessagesWithoutCrashing() {
        val controller = Weft { install(UnityGame) }.get<WeftGameEngine>().createController()

        controller.sendMessage("Hud", "ping")

        assertEquals(WeftGameState.Unsupported::class, controller.state.value::class)
    }
}
