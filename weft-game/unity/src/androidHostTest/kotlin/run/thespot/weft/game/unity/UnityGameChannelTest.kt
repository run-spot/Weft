package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState
import kotlin.test.Test
import kotlin.test.assertEquals

class UnityGameChannelTest {
    private val controller: WeftGameController = WeftGameController()

    @Test
    fun reportsFromTheGameReachTheAttachedController() {
        UnityGameChannel.attach(controller)

        UnityGameChannel.reportLoading(0.5f)
        assertEquals(WeftGameState.Loading(0.5f), controller.state.value)

        UnityGameChannel.reportReady()
        assertEquals(WeftGameState.Running, controller.state.value)

        UnityGameChannel.reportError("The first scene failed to load.")
        assertEquals(
            WeftGameState.Error("The first scene failed to load."),
            controller.state.value,
        )

        UnityGameChannel.detach(controller)
    }

    @Test
    fun aDetachedChannelDropsLateReports() {
        UnityGameChannel.attach(controller)
        UnityGameChannel.detach(controller)

        UnityGameChannel.reportReady()

        assertEquals(WeftGameState.Initializing, controller.state.value)
    }

    @Test
    fun aNonFiniteProgressIsReportedAsNoProgress() {
        UnityGameChannel.attach(controller)

        UnityGameChannel.reportLoading(Float.NaN)

        assertEquals(WeftGameState.Loading(), controller.state.value)
        UnityGameChannel.detach(controller)
    }
}
