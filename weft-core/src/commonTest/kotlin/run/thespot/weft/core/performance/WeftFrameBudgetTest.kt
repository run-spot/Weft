package run.thespot.weft.core.performance

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The scheduler's contract: a frame runs only as much work as its budget allows, priority decides
 * what runs first, a cancelled budget runs nothing more, and progress reports what ran.
 *
 * A manual frame clock and a fake millisecond clock keep the tests deterministic: the test decides
 * when a frame arrives and how long each unit "took", so a budget test never sleeps.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WeftFrameBudgetTest {
    @Test
    fun aFrameRunsOnlyAsMuchWorkAsItsBudgetAllows() = runTest {
        val clock = ManualFrameClock()
        var now = 0L
        val budget = budget(clock = clock, now = { now })
        val ran = mutableListOf<String>()
        repeat(5) { index ->
            budget.submit("unit-$index") {
                ran += "unit-$index"
                now += 4
            }
        }
        assertEquals(5, budget.progress.value.total)

        // Each unit claims 4 ms and the budget is 6 ms, so a frame starts two units and stops: the
        // third would push the frame past its slice.
        clock.tick()
        advanceUntilIdle()
        assertEquals(2, ran.size)
        assertEquals(2, budget.progress.value.completed)

        clock.tick()
        advanceUntilIdle()
        assertEquals(4, ran.size)

        clock.tick()
        advanceUntilIdle()
        assertEquals(5, ran.size)
        assertTrue(budget.progress.value.isComplete)
    }

    @Test
    fun criticalWorkRunsBeforeDeferrableWork() = runTest {
        val clock = ManualFrameClock()
        val budget = budget(clock = clock, frameBudgetMillis = 100)
        val ran = mutableListOf<String>()

        budget.submit("warm cache", WeftWorkPriority.Deferrable) { ran += "warm cache" }
        budget.submit("open database", WeftWorkPriority.CriticalForFirstFrame) { ran += "open database" }
        budget.submit("decode cover", WeftWorkPriority.Deferrable) { ran += "decode cover" }

        clock.tick()
        advanceUntilIdle()

        assertEquals(listOf("open database", "warm cache", "decode cover"), ran)
    }

    @Test
    fun cancellingKeepsWhatRanAndRunsNothingElse() = runTest {
        val clock = ManualFrameClock()
        var now = 0L
        val budget = budget(clock = clock, now = { now })
        val ran = mutableListOf<String>()
        repeat(3) { index ->
            budget.submit("unit-$index") {
                ran += "unit-$index"
                now += 10
            }
        }

        clock.tick()
        advanceUntilIdle()
        assertEquals(1, ran.size)

        budget.cancel()

        val progress = budget.progress.value
        assertTrue(progress.isCancelled)
        assertEquals(WeftBudgetSource.Cancelled, progress.source)
        assertEquals(1, progress.completed)
        assertEquals(3, progress.total)
        assertFalse(progress.isComplete)

        clock.tick()
        advanceUntilIdle()
        assertEquals(1, ran.size)
    }

    @Test
    fun progressReportsTheRunningLabelAndElapsedTime() = runTest {
        val clock = ManualFrameClock()
        var now = 0L
        val budget = budget(clock = clock, now = { now })
        val gate = CompletableDeferred<Unit>()

        budget.submit("build scene") { gate.await() }
        now = 250

        clock.tick()
        advanceUntilIdle()
        assertEquals("build scene", budget.progress.value.currentLabel)
        assertEquals(250, budget.progress.value.elapsedMillis)
        assertEquals(0.0f, budget.progress.value.fraction)

        now = 300
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, budget.progress.value.completed)
        assertEquals(1f, budget.progress.value.fraction)
        assertTrue(budget.progress.value.isComplete)
    }

    @Test
    fun awaitIdleReturnsWhenEveryUnitRan() = runTest {
        val clock = ManualFrameClock()
        val budget = budget(clock = clock, frameBudgetMillis = 100)
        var idle = false

        budget.submit("one") {}
        budget.submit("two") {}
        val waiter = launch {
            budget.awaitIdle()
            idle = true
        }

        clock.tick()
        advanceUntilIdle()

        assertTrue(idle)
        waiter.join()
    }

    @Test
    fun withoutAFrameClockTheBudgetTimeSlices() = runTest {
        val budget = budget(clock = null)
        val ran = mutableListOf<String>()

        budget.submit("one") { ran += "one" }
        advanceUntilIdle()

        assertEquals(listOf("one"), ran)
        assertEquals(WeftBudgetSource.TimeSliced, budget.progress.value.source)
    }

    @Test
    fun aCancelledBudgetRefusesMoreWork() = runTest {
        val budget = budget(clock = ManualFrameClock())

        budget.cancel()

        val thrown = assertFailsWith<IllegalStateException> {
            budget.submit("late") {}
        }
        assertTrue(thrown.message.orEmpty().contains("cancelled"))
    }

    @Test
    fun aUnitHandleDropsQueuedWorkAndTheTotal() = runTest {
        val clock = ManualFrameClock()
        val budget = budget(clock = clock, frameBudgetMillis = 100)
        val ran = mutableListOf<String>()

        val first = budget.submit("first") { ran += "first" }
        budget.submit("second") { ran += "second" }
        assertEquals(2, budget.progress.value.total)

        first.cancel()
        assertEquals(1, budget.progress.value.total)

        clock.tick()
        advanceUntilIdle()

        assertEquals(listOf("second"), ran)
    }

    private fun kotlinx.coroutines.test.TestScope.budget(
        clock: MonotonicFrameClock?,
        frameBudgetMillis: Long = 6,
        now: () -> Long = { 0 },
    ): WeftFrameBudget = WeftFrameBudget(
        scope = this,
        clock = clock,
        frameBudgetMillis = frameBudgetMillis,
        workDispatcher = StandardTestDispatcher(testScheduler),
        nowMillis = now,
    )

    /**
     * A frame clock the test advances by hand.
     *
     * `withFrameNanos` suspends until [tick], which is exactly what a composition's clock does
     * between frames; the value it reports is the frame's timestamp in nanoseconds.
     */
    private class ManualFrameClock : MonotonicFrameClock {
        private val ticks = Channel<Long>(Channel.UNLIMITED)
        private var nowNanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(ticks.receive())

        fun tick(nanos: Long = FrameNanos) {
            nowNanos += nanos
            ticks.trySend(nowNanos)
        }

        private companion object {
            const val FrameNanos: Long = 16_666_667L
        }
    }
}
