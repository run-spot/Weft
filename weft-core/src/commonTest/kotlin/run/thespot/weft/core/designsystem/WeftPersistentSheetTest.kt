package run.thespot.weft.core.designsystem

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.unit.dp
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Behavior of [WeftPersistentSheet]: the two rest positions, the drag that settles between them, and
 * the peek height guard.
 *
 * The arithmetic is a pure function so every case runs on each target without a display, and the
 * guard is exercised through a headless composition because it is the one failure of the public
 * composable that happens before it needs a design system.
 */
class WeftPersistentSheetTest {
    @Test
    fun aDragUpPastHalfTheTravelExpands() {
        val cases = listOf(
            // Sliding half of the travel up settles expanded.
            Triple(96.dp, 400.dp, (-152).dp),
            // Sliding all the way up settles expanded.
            Triple(96.dp, 400.dp, (-380).dp),
        )

        for ((peek, total, drag) in cases) {
            assertEquals(
                true,
                settleSheetOffset(peekHeight = peek, total = total, drag = drag, expanded = false),
                "drag $drag from $peek over $total should expand",
            )
        }
    }

    @Test
    fun aDragDownPastHalfTheTravelCollapses() {
        val cases = listOf(
            Triple(96.dp, 400.dp, 152.dp),
            Triple(96.dp, 400.dp, 400.dp),
        )

        for ((peek, total, drag) in cases) {
            assertEquals(
                false,
                settleSheetOffset(peekHeight = peek, total = total, drag = drag, expanded = true),
                "drag $drag from $peek over $total should collapse",
            )
        }
    }

    @Test
    fun aDragBelowTheThresholdKeepsTheCurrentMode() {
        val cases = listOf(
            // Short of the threshold, either way.
            false to Triple(96.dp, 400.dp, (-151).dp),
            false to Triple(96.dp, 400.dp, 60.dp),
            true to Triple(96.dp, 400.dp, 151.dp),
            true to Triple(96.dp, 400.dp, (-60).dp),
            // A sheet with no travel keeps the caller's mode whatever the drag was.
            false to Triple(96.dp, 96.dp, (-400).dp),
            true to Triple(96.dp, 96.dp, 400.dp),
        )

        for ((expanded, values) in cases) {
            val (peek, total, drag) = values
            assertEquals(
                expanded,
                settleSheetOffset(peekHeight = peek, total = total, drag = drag, expanded = expanded),
                "drag $drag from $peek over $total should keep expanded=$expanded",
            )
        }
    }

    @Test
    fun theCollapsedOffsetNeverGoesNegative() {
        assertEquals(0.dp, sheetTravel(peekHeight = 200.dp, contentHeight = 100.dp))
        assertEquals(0.dp, sheetOffset(peekHeight = 200.dp, contentHeight = 100.dp, expanded = false))
        assertEquals(0.dp, sheetOffset(peekHeight = 96.dp, contentHeight = 96.dp, expanded = false))
        assertEquals(304.dp, sheetTravel(peekHeight = 96.dp, contentHeight = 400.dp))
    }

    @Test
    fun theCallersModeAloneDecidesTheTargetOffset() {
        assertEquals(0.dp, sheetOffset(peekHeight = 96.dp, contentHeight = 400.dp, expanded = true))
        assertEquals(304.dp, sheetOffset(peekHeight = 96.dp, contentHeight = 400.dp, expanded = false))
        // The same inputs always produce the same target: the sheet holds no mode of its own.
        assertEquals(
            sheetOffset(peekHeight = 96.dp, contentHeight = 400.dp, expanded = false),
            sheetOffset(peekHeight = 96.dp, contentHeight = 400.dp, expanded = false),
        )
    }

    @Test
    fun aNegativePeekHeightFails() {
        val thrown = assertFailsWith<IllegalArgumentException> {
            composeHeadless {
                WeftPersistentSheet(
                    expanded = false,
                    onExpandedChange = {},
                    peekHeight = (-1).dp,
                ) {}
            }
        }

        assertTrue(thrown.message.orEmpty().contains("peek height"))
    }
}

/** Runs [content] in a headless composition and disposes it immediately. */
private fun composeHeadless(content: @Composable () -> Unit) {
    val recomposer = Recomposer(EmptyCoroutineContext)
    try {
        val composition = Composition(DiscardingApplier, recomposer)
        composition.setContent(content)
        composition.dispose()
    } finally {
        recomposer.cancel()
    }
}

/** Discards every change: the test asserts on the failure, not on a rendered tree. */
private object DiscardingApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit

    override fun insertBottomUp(index: Int, instance: Unit) = Unit

    override fun remove(index: Int, count: Int) = Unit

    override fun move(from: Int, to: Int, count: Int) = Unit

    override fun onClear() = Unit
}
