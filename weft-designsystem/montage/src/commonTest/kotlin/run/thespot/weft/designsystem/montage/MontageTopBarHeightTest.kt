package run.thespot.weft.designsystem.montage

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The top bar's height is the one number a screen sees from a subtitle: the Compose row and the iOS
 * glass bar both reserve it, so a screen leaves its content the same room on every platform.
 *
 * The other half of the rule — that the iOS glass bar reserves the same number — is pinned in
 * `WeftGlassKit`'s `WeftGlassTopBarMetricsTests.barHeight(subtitle:)`, and the two must move together
 * when the value is measured on a device.
 */
class MontageTopBarHeightTest {
    @Test
    fun aSingleLineBarKeepsTheMeasuredFiftySix() {
        assertEquals(56.dp, montageTopBarHeight(subtitle = null))
    }

    @Test
    fun aBarWithASubtitleReservesOneMoreLine() {
        assertEquals(64.dp, montageTopBarHeight(subtitle = "Apple 계정, 구독, 결제"))
    }

    @Test
    fun aBlankSubtitleIsNotASecondLine() {
        // The contract rejects a blank subtitle before a leaf sees it; should one arrive anyway, the
        // bar keeps the single-line height rather than draw an empty line.
        assertEquals(56.dp, montageTopBarHeight(subtitle = ""))
    }

    @Test
    fun theSubtitleHeightIsTheSharedConstant() {
        // The Compose row and the iOS glass adapter both read these two values; a leaf that hard-codes
        // its own number would drift from the platform bar it is standing in for.
        assertEquals(56.dp, MontageTopBarHeight)
        assertEquals(64.dp, MontageTopBarHeightWithSubtitle)
    }
}
