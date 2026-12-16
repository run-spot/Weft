package run.thespot.weft.designsystem.montage

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The Compose Montage sheet's two measurements: how wide it grows on a wide window, and how far
 * its handle must be pulled before a release dismisses instead of springing back.
 */
class MontageBottomSheetTest {
    @Test
    fun aPhoneWidthSheetMeetsBothEdges() {
        assertEquals(390.dp, montageBottomSheetWidth(390.dp))
    }

    @Test
    fun aWideWindowSheetStopsAtTheCap() {
        // A browser window is far wider than sheet content reads well at; the sheet centres at
        // the cap instead of stretching across the page.
        assertEquals(MontageBottomSheetMaxWidth, montageBottomSheetWidth(1440.dp))
        assertEquals(640.dp, MontageBottomSheetMaxWidth)
    }

    @Test
    fun aContainerExactlyAtTheCapKeepsItsWidth() {
        assertEquals(640.dp, montageBottomSheetWidth(640.dp))
    }

    @Test
    fun aShortPullSpringsBack() {
        assertFalse(
            montageBottomSheetShouldDismiss(
                drag = 40.dp,
                sheetHeight = 480.dp,
                velocityDpPerSecond = 0f,
            ),
        )
    }

    @Test
    fun aPullPastTheDistanceDismisses() {
        assertTrue(
            montageBottomSheetShouldDismiss(
                drag = MontageBottomSheetDismissDistance,
                sheetHeight = 480.dp,
                velocityDpPerSecond = 0f,
            ),
        )
    }

    @Test
    fun aShortSheetDismissesAtAThirdOfItsHeight() {
        // A 180 dp sheet should not need the full 120 dp pull; a third of it is the same intent.
        assertTrue(
            montageBottomSheetShouldDismiss(
                drag = 60.dp,
                sheetHeight = 180.dp,
                velocityDpPerSecond = 0f,
            ),
        )
        assertFalse(
            montageBottomSheetShouldDismiss(
                drag = 59.dp,
                sheetHeight = 180.dp,
                velocityDpPerSecond = 0f,
            ),
        )
    }

    @Test
    fun aDownwardFlingDismissesOnAShorterPull() {
        assertTrue(
            montageBottomSheetShouldDismiss(
                drag = 32.dp,
                sheetHeight = 480.dp,
                velocityDpPerSecond = MontageBottomSheetDismissVelocityDpPerSecond,
            ),
        )
    }

    @Test
    fun aFlingWithoutAPullDoesNotDismiss() {
        assertFalse(
            montageBottomSheetShouldDismiss(
                drag = 8.dp,
                sheetHeight = 480.dp,
                velocityDpPerSecond = 2_000f,
            ),
        )
        assertFalse(
            montageBottomSheetShouldDismiss(
                drag = 0.dp,
                sheetHeight = 480.dp,
                velocityDpPerSecond = 2_000f,
            ),
        )
    }

    @Test
    fun anUpwardReleaseNeverDismisses() {
        assertFalse(
            montageBottomSheetShouldDismiss(
                drag = 40.dp,
                sheetHeight = 480.dp,
                velocityDpPerSecond = -2_000f,
            ),
        )
    }
}
