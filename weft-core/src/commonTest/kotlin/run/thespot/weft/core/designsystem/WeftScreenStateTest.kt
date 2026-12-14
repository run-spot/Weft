package run.thespot.weft.core.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import run.thespot.weft.core.game.WeftGameState

/**
 * The screen-state model: what it rejects, how the engine lifecycle maps into it, and the timing
 * rules every screen shares.
 */
class WeftScreenStateTest {
    @Test
    fun loadingProgressOutsideTheUnitRangeIsRejected() {
        assertFailsWith<IllegalArgumentException> { WeftScreenState.Loading(progress = 1.5f) }
        assertFailsWith<IllegalArgumentException> { WeftScreenState.Loading(progress = -0.1f) }
        // `null` is the indeterminate case and is always allowed.
        assertEquals(null, WeftScreenState.Loading(progress = null).progress)
    }

    @Test
    fun aFailedStateNeedsAReaderFacingMessage() {
        assertFailsWith<IllegalArgumentException> {
            WeftScreenState.Failed(kind = WeftFailureKind.Server, message = " ")
        }
    }

    @Test
    fun aStateActionNeedsALabel() {
        assertFailsWith<IllegalArgumentException> { WeftStateAction(label = "", onClick = {}) }
    }

    @Test
    fun theEngineLifecycleMapsOntoScreenStatesWithoutReplacingIt() {
        assertEquals(WeftScreenState.Loading(), WeftGameState.Initializing.toScreenState())
        assertEquals(WeftScreenState.Loading(0.4f), WeftGameState.Loading(0.4f).toScreenState())
        assertSame(WeftScreenState.Ready, WeftGameState.Running.toScreenState())
        assertSame(WeftScreenState.Ready, WeftGameState.Paused.toScreenState())

        val error = WeftGameState.Error("The scene failed to build.").toScreenState()
        assertTrue(error is WeftScreenState.Failed)
        assertEquals(WeftFailureKind.Unknown, error.kind)
        assertEquals("The scene failed to build.", error.message)
        assertNull(error.retry)

        // An engine with no runtime on this target is a configuration outcome: the reader gets the
        // reason and no retry, not an apology for an error they did not cause.
        val unsupported = WeftGameState.Unsupported("The browser has no game runtime.").toScreenState()
        assertTrue(unsupported is WeftScreenState.Failed)
        assertEquals("The browser has no game runtime.", unsupported.message)
        assertNull(unsupported.retry)
    }

    @Test
    fun anEmptyStateCarriesItsMarkAndAction() {
        var created = false
        val action = WeftStateAction(label = "Add a place", onClick = { created = true })

        val empty = WeftScreenState.Empty(
            title = "No saved places",
            body = "Places you save appear here.",
            action = action,
        )

        empty.action?.onClick?.invoke()
        assertTrue(created)
        assertEquals("Add a place", empty.action?.label)
    }

    @Test
    fun theTimingRulesStayAtTheDesignedNumbers() {
        assertEquals(300L, WeftStateTiming.ShowDelayMillis)
        assertEquals(400L, WeftStateTiming.MinimumOverlayMillis)
        assertEquals(0.32f, WeftStateTiming.OverlayScrimAlpha)
    }
}
