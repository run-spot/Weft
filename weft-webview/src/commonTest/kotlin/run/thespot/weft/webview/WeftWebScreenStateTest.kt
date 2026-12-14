package run.thespot.weft.webview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import run.thespot.weft.core.designsystem.WeftScreenState

/** A page load reaches a screen's overlay through one mapping, without replacing the web-view state. */
class WeftWebScreenStateTest {
    @Test
    fun thePageLifecycleMapsOntoScreenStates() {
        assertEquals(WeftScreenState.Loading(), WeftWebLoadingState.Initializing.toScreenState())
        assertEquals(
            WeftScreenState.Loading(0.35f),
            WeftWebLoadingState.Loading(0.35f).toScreenState(),
        )
        assertSame(WeftScreenState.Ready, WeftWebLoadingState.Finished.toScreenState())
    }
}
