package run.thespot.weft.core.performance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

/**
 * How soon a piece of budget work has to run.
 *
 * [CriticalForFirstFrame] work runs before the screen's first frame, so a unit that the frame cannot
 * be drawn without keeps its place at the head of the queue. [Deferrable] work waits while anything
 * critical is queued: warming a cache or decoding a thumbnail is worth a frame, an empty first
 * frame is not.
 */
public enum class WeftWorkPriority {
    /** Belongs before the screen's first frame, ahead of any [Deferrable] unit. */
    CriticalForFirstFrame,

    /** May run later; yields to every [CriticalForFirstFrame] unit still queued. */
    Deferrable,
}

/**
 * How expensive a unit is expected to be, which decides the lane it runs on.
 *
 * The hint is the caller's estimate, not a measurement: [Heavy] sends the unit to a worker
 * dispatcher so a frame callback never blocks on it, and every other value runs the unit inside the
 * frame's time slice.
 */
public enum class WeftCostHint {
    /** A few milliseconds at most: a small allocation, a short loop, one row's layout data. */
    Cheap,

    /** Tens of milliseconds: decoding one image, parsing one payload, diffing one page. */
    Medium,

    /** Long enough to drop frames if it ran in a callback: opening a database, building a scene. */
    Heavy,

    /** Not known yet; treated as [Medium]. */
    Unknown,
}

/**
 * Where the scheduler's timing comes from, and whether it is still running.
 *
 * [Measured] and [TimeSliced] describe the yield mechanism, which a screen can show so a slow
 * device's fallback is visible instead of hidden. [Cancelled] replaces both once
 * [WeftFrameBudget.cancel] is called.
 */
public enum class WeftBudgetSource {
    /** Timing follows the composition's frame clock: one batch per rendered frame. */
    Measured,

    /** No frame clock was available, so batches are separated by a delay of the budget instead. */
    TimeSliced,

    /** The budget was cancelled; no further unit runs and the counters stay where they stopped. */
    Cancelled,
}

/**
 * The scheduler's progress, in the shape a loading UI binds to.
 *
 * [completed] and [total] are counts of submitted units, not of bytes or stages, so a progress bar
 * built from [fraction] advances once per unit. A unit whose label a screen shows is reported
 * through [currentLabel] while it runs.
 *
 * @param completed units that have finished, or units before the current one in a cancelled budget.
 * @param total units submitted so far; a cancelled budget keeps the total it reached.
 * @param currentLabel the label of the unit running now, or `null` between units.
 * @param elapsedMillis wall-clock time since the first unit was submitted.
 * @param source how the budget yields, and whether it was cancelled.
 */
public data class WeftBudgetProgress(
    public val completed: Int = 0,
    public val total: Int = 0,
    public val currentLabel: String? = null,
    public val elapsedMillis: Long = 0,
    public val source: WeftBudgetSource = WeftBudgetSource.Measured,
) {
    /** Completed work as a fraction in `0f..1f`, or `null` before anything was submitted. */
    public val fraction: Float?
        get() = if (total == 0) null else completed.toFloat() / total

    /** Whether every submitted unit finished. A cancelled budget is never complete. */
    public val isComplete: Boolean
        get() = total > 0 && completed >= total && source != WeftBudgetSource.Cancelled

    /** Whether [WeftFrameBudget.cancel] ended the budget. */
    public val isCancelled: Boolean
        get() = source == WeftBudgetSource.Cancelled
}

/**
 * One submitted unit of work, returned by [WeftFrameBudget.submit] so the caller can cancel it.
 *
 * A handle outlives its unit: [cancel] after the unit ran does nothing.
 */
public class WeftWorkHandle internal constructor(
    private val budget: WeftFrameBudget,
    internal val entry: WeftBudgetEntry,
) {
    /**
     * Removes the unit from the queue if it has not run yet.
     *
     * A unit already running is not interrupted; a unit dropped this way is also taken out of the
     * [WeftBudgetProgress.total], so a screen's progress bar keeps meaning what it shows.
     */
    public fun cancel() {
        budget.cancelEntry(entry)
    }
}

/**
 * Runs submitted work in slices of a frame's time, so heavy initialization never blocks a frame.
 *
 * A screen's expensive start — opening a database, warming a cache, decoding thumbnails, building a
 * scene — either runs in one burst on the main thread, which freezes the first frame, or is split by
 * hand into a chain of `LaunchedEffect`s that every screen writes differently. This budget is the
 * split, once: units are queued with [submit], and the scheduler runs as many as fit in
 * [frameBudgetMillis] per rendered frame and then yields to the next frame.
 *
 * ```kotlin
 * val budget = rememberWeftFrameBudget()
 * var progress by remember { mutableStateOf(WeftBudgetProgress()) }
 *
 * LaunchedEffect(Unit) {
 *     budget.submit("open database", WeftWorkPriority.CriticalForFirstFrame, WeftCostHint.Heavy) {
 *         database = openDatabase()
 *     }
 *     budget.submit("warm thumbnails", costHint = WeftCostHint.Medium) { warmThumbnails() }
 *     budget.progress.collect { progress = it }
 * }
 * LaunchedEffect(progress.isComplete) { if (progress.isComplete) screenState = WeftScreenState.Ready }
 * ```
 *
 * Two lanes keep the budget honest. A unit hinted [WeftCostHint.Heavy] runs on [workDispatcher] (a
 * background dispatcher by default) with one unit at a time, so it never occupies a frame callback;
 * every other unit runs inside the frame slice itself. Units are taken in priority order, then in
 * submission order.
 *
 * Without a [clock] — outside a composition, for example in an application-level initializer — the
 * scheduler separates batches with `delay(frameBudgetMillis)` instead of a frame tick and reports
 * [WeftBudgetSource.TimeSliced]. The work still runs in slices; it just is not aligned to a display.
 *
 * Cancellation is terminal: a screen that leaves calls [cancel], and the budget drops what is queued,
 * keeps the [WeftBudgetProgress] counters it reached, and refuses further work. One budget per screen
 * or per initialization, not one per app.
 *
 * @param scope the scope the scheduler runs in; cancel it, or call [cancel], when the screen leaves.
 * @param clock the frame clock to yield to, or `null` to time-slice with [frameBudgetMillis].
 * @param frameBudgetMillis how much work one frame may take, in milliseconds. The default leaves the
 *   other two thirds of a 60 Hz frame for composition, layout, and drawing.
 */
public class WeftFrameBudget internal constructor(
    private val scope: CoroutineScope,
    private val clock: MonotonicFrameClock?,
    public val frameBudgetMillis: Long,
    private val workDispatcher: CoroutineDispatcher,
    private val nowMillis: () -> Long,
) {
    /**
     * Creates a budget that yields to [clock], or time-slices when it is `null`.
     *
     * @param scope the scope the scheduler runs in.
     * @param clock the composition's frame clock, or `null` when there is none.
     * @param frameBudgetMillis how much work one frame may take.
     */
    public constructor(
        scope: CoroutineScope,
        clock: MonotonicFrameClock? = null,
        frameBudgetMillis: Long = DefaultFrameBudgetMillis,
    ) : this(
        scope = scope,
        clock = clock,
        frameBudgetMillis = frameBudgetMillis,
        workDispatcher = Dispatchers.Default,
        nowMillis = weftMonotonicMillis(),
    )

    init {
        require(frameBudgetMillis > 0) {
            "A frame budget must be positive, but was $frameBudgetMillis ms."
        }
    }

    private val state = MutableStateFlow(BudgetState())

    private val mutableProgress = MutableStateFlow(
        WeftBudgetProgress(
            source = if (clock == null) WeftBudgetSource.TimeSliced else WeftBudgetSource.Measured,
        ),
    )

    /** Progress of the queued work, in the shape a loading UI binds to. */
    public val progress: StateFlow<WeftBudgetProgress> = mutableProgress.asStateFlow()

    @Suppress("unused")
    private var worker: Job? = null

    private var sequence = 0L

    /**
     * Queues one unit of work.
     *
     * The unit starts on a later frame, never inside this call: a caller can submit from a click
     * handler or a composition without doing the work there.
     *
     * @param label what the unit is doing, shown as [WeftBudgetProgress.currentLabel] and used by a
     *   performance report to attribute a long frame. Keep it short and specific — "decode cover",
     *   not "loading".
     * @param priority whether the unit belongs before the first frame or may wait.
     * @param costHint the caller's estimate of the unit's cost, which decides its lane.
     * @param block the work itself. A suspension inside it yields like any other coroutine.
     * @return a handle whose [WeftWorkHandle.cancel] drops the unit while it is still queued.
     * @throws IllegalStateException when the budget was already cancelled.
     */
    public fun submit(
        label: String,
        priority: WeftWorkPriority = WeftWorkPriority.Deferrable,
        costHint: WeftCostHint = WeftCostHint.Unknown,
        block: suspend () -> Unit,
    ): WeftWorkHandle {
        require(label.isNotBlank()) { "A budget unit needs a label." }
        check(!state.value.cancelled) {
            "This WeftFrameBudget was cancelled; create one per screen instead of reusing it."
        }
        val entry = WeftBudgetEntry(
            label = label,
            priority = priority,
            costHint = costHint,
            sequence = sequence++,
            block = block,
        )
        var accepted = false
        state.update { current ->
            if (current.cancelled) {
                current
            } else {
                accepted = true
                current.copy(
                    entries = current.entries + entry,
                    total = current.total + 1,
                    startedAtMillis = current.startedAtMillis ?: nowMillis(),
                )
            }
        }
        check(accepted) { "This WeftFrameBudget was cancelled; create one per screen instead of reusing it." }
        publishProgress()
        startWorkerIfIdle()
        return WeftWorkHandle(this, entry)
    }

    /**
     * Stops the budget: queued units never run, a running unit is cancelled, and the counters stay
     * where they stopped with [WeftBudgetSource.Cancelled].
     *
     * A screen calls this when it leaves. The budget is not reusable afterwards.
     */
    public fun cancel() {
        state.update { current ->
            if (current.cancelled) {
                current
            } else {
                current.copy(entries = emptyList(), cancelled = true, running = false)
            }
        }
        worker?.cancel()
        worker = null
        mutableProgress.update {
            it.copy(currentLabel = null, source = WeftBudgetSource.Cancelled, elapsedMillis = elapsed())
        }
    }

    /**
     * Suspends until every submitted unit has finished, or returns immediately when the queue is
     * empty. A cancelled budget returns once the running unit stops; it does not run the rest.
     */
    public suspend fun awaitIdle() {
        state.first { !it.running && it.entries.isEmpty() }
    }

    internal fun cancelEntry(entry: WeftBudgetEntry) {
        var removed = false
        state.update { current ->
            if (current.entries.contains(entry)) {
                removed = true
                current.copy(entries = current.entries - entry, total = current.total - 1)
            } else {
                current
            }
        }
        if (removed) publishProgress()
    }

    private fun startWorkerIfIdle() {
        var start = false
        state.update { current ->
            if (current.running || current.cancelled || current.entries.isEmpty()) {
                current
            } else {
                start = true
                current.copy(running = true)
            }
        }
        if (start) {
            worker = scope.launch { drain() }
        }
    }

    private suspend fun drain() {
        var frameStarted = false
        var spentInFrame = 0L
        while (true) {
            val current = state.value
            if (current.cancelled || current.entries.isEmpty()) break
            if (!frameStarted || spentInFrame >= frameBudgetMillis) {
                awaitFrame()
                frameStarted = true
                spentInFrame = 0L
            }
            val entry = pollNext() ?: break
            if (state.value.cancelled) break
            mutableProgress.update { it.copy(currentLabel = entry.label, elapsedMillis = elapsed()) }
            val unitStart = nowMillis()
            runEntry(entry)
            spentInFrame += nowMillis() - unitStart
            completeEntry()
        }
        state.update { it.copy(running = false) }
        publishProgress()
        if (state.value.entries.isNotEmpty() && !state.value.cancelled) startWorkerIfIdle()
    }

    private suspend fun runEntry(entry: WeftBudgetEntry) {
        if (entry.costHint == WeftCostHint.Heavy) {
            withContext(workDispatcher) { entry.block() }
        } else {
            entry.block()
        }
    }

    private suspend fun awaitFrame() {
        val frameClock = clock
        if (frameClock == null) {
            delay(frameBudgetMillis)
        } else {
            frameClock.withFrameNanos { }
        }
    }

    private fun pollNext(): WeftBudgetEntry? {
        var picked: WeftBudgetEntry? = null
        state.update { current ->
            val next = current.entries.minWithOrNull(ENTRY_ORDER)
            if (next == null) {
                current
            } else {
                picked = next
                current.copy(entries = current.entries - next)
            }
        }
        return picked
    }

    private fun completeEntry() {
        state.update {
            it.copy(completed = it.completed + 1)
        }
        publishProgress()
    }

    private fun publishProgress() {
        val current = state.value
        mutableProgress.update {
            it.copy(
                completed = current.completed,
                total = current.total,
                currentLabel = it.currentLabel?.takeIf { current.running },
                elapsedMillis = elapsed(),
                source = if (current.cancelled) WeftBudgetSource.Cancelled else it.source,
            )
        }
    }

    private fun elapsed(): Long {
        val started = state.value.startedAtMillis ?: return 0L
        return (nowMillis() - started).coerceAtLeast(0L)
    }

    private data class BudgetState(
        val entries: List<WeftBudgetEntry> = emptyList(),
        val total: Int = 0,
        val completed: Int = 0,
        val running: Boolean = false,
        val cancelled: Boolean = false,
        val startedAtMillis: Long? = null,
    )

    public companion object {
        /**
         * How much work one frame may take by default, in milliseconds.
         *
         * A 60 Hz frame is 16.6 ms and composition, layout, and drawing need most of it, so a third
         * is the slice a batch gets. At 120 Hz the frame is 8.3 ms and a caller that measures its own
         * frames passes `4` instead.
         */
        public const val DefaultFrameBudgetMillis: Long = 6

        private val ENTRY_ORDER: Comparator<WeftBudgetEntry> =
            compareBy<WeftBudgetEntry> { it.priority.ordinal }.thenBy { it.sequence }
    }
}

/**
 * Remembers a [WeftFrameBudget] wired to the composition's frame clock.
 *
 * The budget yields to the same clock the screen recomposes on, so a batch ends when the next frame
 * is due, and the budget is cancelled when the composable leaves the composition.
 *
 * @param frameBudgetMillis how much work one frame may take.
 */
@Composable
public fun rememberWeftFrameBudget(
    frameBudgetMillis: Long = WeftFrameBudget.DefaultFrameBudgetMillis,
): WeftFrameBudget {
    val scope = rememberCoroutineScope()
    val clock = scope.coroutineContext[MonotonicFrameClock]
    val budget = remember(scope, clock, frameBudgetMillis) {
        WeftFrameBudget(scope = scope, clock = clock, frameBudgetMillis = frameBudgetMillis)
    }
    DisposableEffect(budget) {
        onDispose { budget.cancel() }
    }
    return budget
}

/**
 * A millisecond clock the performance types measure with.
 *
 * It is monotonic rather than wall-clock: a frame budget and a report measure durations, and a
 * device that corrects its clock must not make a unit look like it ran backwards.
 */
internal fun weftMonotonicMillis(): () -> Long {
    val origin = TimeSource.Monotonic.markNow()
    return { origin.elapsedNow().inWholeMilliseconds }
}

/**
 * One queued unit: what a caller submitted, and the order it was submitted in.
 *
 * The scheduler orders by priority and then by [sequence], so two critical units keep the order they
 * were submitted in and a unit never jumps ahead of one that arrived earlier at the same priority.
 */
internal class WeftBudgetEntry(
    val label: String,
    val priority: WeftWorkPriority,
    val costHint: WeftCostHint,
    val sequence: Long,
    val block: suspend () -> Unit,
)
