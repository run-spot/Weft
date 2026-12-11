package run.thespot.weft.core.designsystem

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp

/**
 * What a `WeftBottomSheet` remembers when the sheet closes, reopens, or is swapped for another one.
 *
 * The behavior is the difference between `remember` and `rememberSaveable` inside a sheet: a closed
 * sheet leaves the composition, so plain `remember` starts over on every opening, while the values
 * the content stores with `rememberSaveable` are kept under the sheet's `stateKey` and restored when
 * that key is shown again. The tests drive a real (headless) composition and recompose it, so entering
 * and leaving the sheet's content is the same transition a device performs.
 */
class WeftBottomSheetStateTest {

    @Test
    fun aClosedSheetRestoresTheValuesSavedUnderItsKey() {
        val visible = mutableStateOf(true)
        val counter = TrackedValue()

        val session = ComposeSession()
        try {
            session.startWithSheet {
                WeftBottomSheet(
                    visible = visible.value,
                    onDismissRequest = { visible.value = false },
                    stateKey = "filters",
                ) {
                    // The value a filter sheet would keep: a star rating, a sort order, a query.
                    var count by rememberSaveable { mutableStateOf(0) }
                    counter.value = count
                    counter.bump = { count += 1 }
                    counter.compositions += 1
                }
            }

            assertEquals(0, counter.value, "the sheet opens on the content's initial value")
            val compositionsWhileOpen = counter.compositions

            counter.bump?.invoke()
            session.recompose()
            assertEquals(1, counter.value)

            // Closing the sheet takes the content out of the composition: it is not composed again,
            // and the probe keeps only the last value it saw.
            visible.value = false
            session.recompose()
            assertEquals(
                compositionsWhileOpen + 1,
                counter.compositions,
                "a closed sheet does not compose its content",
            )
            counter.value = null

            // Reopening it under the same key composes the content again and restores what the reader
            // entered instead of starting from the initial value.
            visible.value = true
            session.recompose()
            assertEquals(compositionsWhileOpen + 2, counter.compositions)
            assertEquals(
                1,
                counter.value,
                "rememberSaveable state is restored when the same stateKey opens again",
            )
        } finally {
            session.close()
        }
    }

    @Test
    fun separateKeysKeepTheirOwnValuesWhileAnotherSheetIsOpen() {
        val openKey = mutableStateOf<Any?>("sort")
        val probe = TrackedValue()

        val session = ComposeSession()
        try {
            session.startWithSheet {
                WeftBottomSheet(
                    visible = openKey.value != null,
                    onDismissRequest = { openKey.value = null },
                    stateKey = openKey.value,
                ) {
                    // Both sheets store their choice in the same call site; only stateKey tells them
                    // apart.
                    var choice by rememberSaveable { mutableStateOf(0) }
                    probe.value = choice
                    probe.bump = { choice += 1 }
                }
            }

            assertEquals(0, probe.value)
            probe.bump?.invoke()
            session.recompose()
            assertEquals(1, probe.value, "the sort sheet keeps its own choice")

            // Swapping to the filter sheet starts that sheet's own state instead of inheriting the
            // sort sheet's value.
            openKey.value = "filters"
            session.recompose()
            assertEquals(
                0,
                probe.value,
                "a different stateKey opens on its own initial value, not the previous sheet's",
            )
            probe.bump?.invoke()
            session.recompose()
            assertEquals(1, probe.value)

            // Coming back to the sort sheet finds the value it was left with.
            openKey.value = "sort"
            session.recompose()
            assertEquals(1, probe.value, "the sort sheet still holds the value it was left with")
        } finally {
            session.close()
        }
    }
}

/** Records the value a sheet's content currently shows and lets the test change it. */
private class TrackedValue {
    var value: Int? = null
    var bump: (() -> Unit)? = null

    /** How many times the sheet content ran, so a closed sheet can be told from a recomposition. */
    var compositions: Int = 0
}

/**
 * A headless composition that reapplies one frame per [recompose] call.
 *
 * The frame clock is driven by hand: `Snapshot.sendApplyNotifications()` marks the invalidation and a
 * frame lets the recomposer apply it, which is what a display would do between state changes.
 */
private class ComposeSession {
    private val frameClock = BroadcastFrameClock()
    private val context = Dispatchers.Unconfined + frameClock
    private val recomposer = Recomposer(context)
    private val scope = CoroutineScope(context)
    private var job: Job? = null
    private var composition: Composition? = null
    private var frame = 0L

    /** Composes [content] as an installed app would, with the saveable registry a host provides. */
    fun startWithSheet(content: @Composable () -> Unit) {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        job = scope.launch { recomposer.runRecomposeAndApplyChanges() }
        composition = Composition(NoOpSheetApplier, recomposer).apply {
            // The sheet's own `SaveableStateProvider` supplies the saveable registry to its content,
            // which is why these tests need no host activity.
            setContent { WeftApp(weft) { content() } }
        }
    }

    fun recompose() {
        Snapshot.sendApplyNotifications()
        frame += 1
        frameClock.sendFrame(frame)
    }

    fun close() {
        composition?.dispose()
        job?.cancel()
        recomposer.cancel()
        scope.cancel()
    }
}

/** Discards every change: the tests assert on captured values, not on a rendered tree. */
private object NoOpSheetApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit

    override fun insertBottomUp(index: Int, instance: Unit) = Unit

    override fun remove(index: Int, count: Int) = Unit

    override fun move(from: Int, to: Int, count: Int) = Unit

    override fun onClear() = Unit
}
