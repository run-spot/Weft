package run.thespot.weft.core.performance

import kotlin.math.ceil
import kotlin.time.TimeSource

/**
 * One frame the app drew, with the label of the work that was running when it was drawn.
 *
 * @param frameMillis how long the frame took, in milliseconds.
 * @param label what the app attributed the frame to, or `null` when it recorded no label.
 */
public data class WeftFrameSample(
    public val frameMillis: Float,
    public val label: String?,
)

/**
 * Main-thread work that held a frame longer than the report's threshold.
 *
 * @param label what ran, in the caller's words.
 * @param durationMillis how long it held the thread.
 * @param atMillis milliseconds since the report was created.
 */
public data class WeftLongTask(
    public val label: String,
    public val durationMillis: Float,
    public val atMillis: Long,
)

/**
 * A point a caller marked, for example the process start, the first frame, or the moment a screen
 * became interactive.
 *
 * @param name the caller's name for the mark.
 * @param atMillis milliseconds since the report was created.
 */
public data class WeftPerfMark(
    public val name: String,
    public val atMillis: Long,
)

/**
 * One sample from an engine that reports frames on its own clock, such as Bevy.
 *
 * @param framesPerSecond the engine's average frames per second over its reporting window.
 * @param frameCount how many frames the engine has drawn in total.
 * @param meanFrameMillis `1000 / framesPerSecond`, or `0` when the engine reported no rate.
 * @param atMillis milliseconds since the report was created.
 */
public data class WeftEngineSample(
    public val framesPerSecond: Float,
    public val frameCount: Long,
    public val meanFrameMillis: Float,
    public val atMillis: Long,
)

/** Where a number in a [WeftPerfSnapshot] came from. */
public enum class WeftPerfSource {
    /** Frame times the app measured itself, one entry per frame. */
    Measured,

    /** A rate an engine reported for a window of its own frames. */
    Sampled,
}

/**
 * A performance report read at one moment.
 *
 * [worstFrameMillis] is only meaningful when [worstFrameAvailable] is `true`. An engine that reports
 * an average rate for a window cannot say which of its frames was slowest, and a snapshot that
 * invented a worst frame from an average would send a reader to the wrong place: a single 300 ms
 * frame disappears into a healthy-looking average, which is exactly the failure this report exists
 * to end. So the report says it has no measured worst frame instead of guessing one.
 *
 * Percentiles are nearest-rank over the measured frames: the reported value is a frame the app
 * actually drew, not an interpolation between two.
 *
 * @param frameCount how many measured frames the buffer still holds.
 * @param worstFrameMillis the longest measured frame, or `0f` when none was measured.
 * @param worstFrameAvailable whether a measured frame exists to take [worstFrameMillis] from.
 * @param meanFrameMillis the arithmetic mean of the measured frames.
 * @param p50FrameMillis the median measured frame.
 * @param p95FrameMillis the frame at or below which 95% of measured frames fall.
 * @param p99FrameMillis the frame at or below which 99% of measured frames fall.
 * @param longTasks the long tasks the report kept, oldest first.
 * @param marks the marks the caller set, in the order they were set.
 * @param engineSamples the engine samples the report kept, oldest first.
 * @param sources which kinds of number this snapshot contains.
 */
public data class WeftPerfSnapshot(
    public val frameCount: Int,
    public val worstFrameMillis: Float,
    public val worstFrameAvailable: Boolean,
    public val meanFrameMillis: Float,
    public val p50FrameMillis: Float,
    public val p95FrameMillis: Float,
    public val p99FrameMillis: Float,
    public val longTasks: List<WeftLongTask>,
    public val marks: List<WeftPerfMark>,
    public val engineSamples: List<WeftEngineSample>,
    public val sources: Set<WeftPerfSource>,
) {
    /** The marks as `name at N ms`, joined for a bug report. */
    public val marksSummary: String
        get() = marks.joinToString(", ") { "${it.name} at ${it.atMillis} ms" }
}

/**
 * Measures the frames an app draws and the work that runs long, and writes one summary a bug report
 * can carry.
 *
 * An FPS average answers the wrong question: a screen that stutters once for 300 ms and is smooth
 * for the next second averages well, and the reader never learns which frame went wrong. This report
 * keeps the individual frame times in a ring buffer, so it can answer the questions a developer
 * actually asks — how long was the worst frame, how bad is the tail (p95/p99), which labelled task
 * held the main thread, and when did the app reach its first frame.
 *
 * ```kotlin
 * val report = remember { WeftPerfReport() }
 * LaunchedEffect(Unit) {
 *     report.recording = true
 *     report.mark("process-start")
 *     // ... after the first frame is drawn
 *     report.mark("first-frame")
 * }
 * withFrameNanos { report.frame(it) }
 * ```
 *
 * Recording is opt-in. While [recording] is `false`, [frame], [longTask], and [recordEngineSample]
 * return before touching the buffer, and the buffer is not allocated at all until recording starts;
 * a release build that never enables it pays a boolean check per frame.
 *
 * The report is not thread-safe by design: a frame is recorded from the thread that draws it, so one
 * thread owns the buffer. Marks may be set from any coroutine on that thread.
 *
 * @param capacity how many frame times the ring buffer keeps; the newest frames win.
 * @param longTaskThresholdMillis the duration at or above which [longTask] keeps a task.
 */
public class WeftPerfReport internal constructor(
    public val capacity: Int,
    public val longTaskThresholdMillis: Long,
    private val nowMillis: () -> Long,
) {
    /**
     * Creates an empty report.
     *
     * @param capacity how many frame times to keep; the newest frames win.
     * @param longTaskThresholdMillis the duration at or above which a long task is kept. 50 ms is
     *   three frames at 60 Hz, and the threshold Android's own `Choreographer` logging uses.
     */
    public constructor(
        capacity: Int = 240,
        longTaskThresholdMillis: Long = 50L,
    ) : this(capacity, longTaskThresholdMillis, weftMonotonicMillis())

    init {
        require(capacity > 0) { "A performance report needs room for at least one frame." }
        require(longTaskThresholdMillis > 0) {
            "A long-task threshold must be positive, but was $longTaskThresholdMillis ms."
        }
    }

    private val origin = nowMillis()

    private var frameTimes: FloatArray? = null

    private var frameLabels: Array<String?>? = null

    private var frameIndex = 0

    private var measuredFrames = 0

    private val longTasks = ArrayDeque<WeftLongTask>()

    private val marks = mutableListOf<WeftPerfMark>()

    private val engineSamples = ArrayDeque<WeftEngineSample>()

    /**
     * Whether the report is collecting. Setting it to `true` allocates the ring buffer; setting it
     * back to `false` stops recording and keeps what was collected until [reset].
     */
    public var recording: Boolean = false
        set(value) {
            if (value && field != value) {
                frameTimes = frameTimes ?: FloatArray(capacity)
                frameLabels = frameLabels ?: arrayOfNulls(capacity)
            }
            field = value
        }

    private val elapsed: Long
        get() = (nowMillis() - origin).coerceAtLeast(0L)

    /**
     * Records one drawn frame.
     *
     * @param frameTimeNanos the frame's duration in nanoseconds, as the frame clock reports it.
     * @param label the work the app attributes the frame to, or `null` for none.
     */
    public fun frame(frameTimeNanos: Long, label: String? = null) {
        if (!recording) return
        val times = frameTimes ?: return
        val labels = frameLabels ?: return
        times[frameIndex] = frameTimeNanos / NanosPerMilli
        labels[frameIndex] = label
        frameIndex = (frameIndex + 1) % capacity
        measuredFrames += 1
    }

    /**
     * Records a task that held the main thread.
     *
     * A caller may report every task it runs; the report keeps only those at or above
     * [longTaskThresholdMillis]. The list is bounded by [capacity], oldest dropped first.
     *
     * @param label what ran, in the caller's words.
     * @param durationNanos how long it held the thread, in nanoseconds.
     */
    public fun longTask(label: String, durationNanos: Long) {
        if (!recording) return
        val durationMillis = durationNanos / NanosPerMilli
        if (durationMillis < longTaskThresholdMillis) return
        if (longTasks.size >= capacity) longTasks.removeFirst()
        longTasks.addLast(WeftLongTask(label, durationMillis, elapsed))
    }

    /**
     * Marks a point in time, for example `process-start`, `first-frame`, or `interactive`.
     *
     * Marks are kept whether or not the report is [recording]: they cost one list entry and they are
     * the part of a report a reader needs even when frame recording was off.
     *
     * @param name the caller's name for the mark; a repeated name is kept as another mark.
     */
    public fun mark(name: String) {
        require(name.isNotBlank()) { "A performance mark needs a name." }
        marks += WeftPerfMark(name, elapsed)
    }

    /**
     * Records a frame rate an engine reported for a window of its own frames.
     *
     * @param framesPerSecond the engine's average over its reporting window.
     * @param frameCount how many frames the engine has drawn in total.
     */
    public fun recordEngineSample(framesPerSecond: Float, frameCount: Long) {
        if (!recording) return
        val sample = WeftEngineSample(
            framesPerSecond = framesPerSecond,
            frameCount = frameCount,
            meanFrameMillis = if (framesPerSecond > 0f) 1000f / framesPerSecond else 0f,
            atMillis = elapsed,
        )
        if (engineSamples.size >= capacity) engineSamples.removeFirst()
        engineSamples.addLast(sample)
    }

    /** The current report: frame times, tail percentiles, long tasks, marks, and engine samples. */
    public fun snapshot(): WeftPerfSnapshot {
        val times = frameTimes
        val count = minOf(measuredFrames, capacity)
        val measured = if (times == null || count == 0) {
            FloatArray(0)
        } else {
            if (measuredFrames <= capacity) {
                times.copyOfRange(0, count)
            } else {
                FloatArray(count) { offset ->
                    times[(frameIndex + offset) % capacity]
                }
            }
        }
        measured.sort()
        val sources = buildSet {
            if (measured.isNotEmpty()) add(WeftPerfSource.Measured)
            if (engineSamples.isNotEmpty()) add(WeftPerfSource.Sampled)
        }
        return WeftPerfSnapshot(
            frameCount = measured.size,
            worstFrameMillis = measured.lastOrNull() ?: 0f,
            worstFrameAvailable = measured.isNotEmpty(),
            meanFrameMillis = if (measured.isEmpty()) 0f else measured.average().toFloat(),
            p50FrameMillis = percentile(measured, 0.50f),
            p95FrameMillis = percentile(measured, 0.95f),
            p99FrameMillis = percentile(measured, 0.99f),
            longTasks = longTasks.toList(),
            marks = marks.toList(),
            engineSamples = engineSamples.toList(),
            sources = sources,
        )
    }

    /**
     * A compact, log-friendly report for a bug report: one line of frame numbers, one line of long
     * tasks, one line of marks, and one line of engine samples, each omitted when empty.
     */
    public fun summary(): String {
        val snapshot = snapshot()
        val lines = mutableListOf<String>()
        if (snapshot.worstFrameAvailable) {
            lines += buildString {
                append("frames: ${snapshot.frameCount} measured, ")
                append("worst ${formatMillis(snapshot.worstFrameMillis)} ms, ")
                append("p99 ${formatMillis(snapshot.p99FrameMillis)} ms, ")
                append("p95 ${formatMillis(snapshot.p95FrameMillis)} ms, ")
                append("p50 ${formatMillis(snapshot.p50FrameMillis)} ms, ")
                append("mean ${formatMillis(snapshot.meanFrameMillis)} ms")
            }
        } else {
            lines += "frames: none measured"
        }
        if (snapshot.longTasks.isNotEmpty()) {
            lines += snapshot.longTasks.joinToString(
                prefix = "long tasks (>=$longTaskThresholdMillis ms): ",
                separator = "; ",
            ) { task -> "${task.label} ${formatMillis(task.durationMillis)} ms at ${task.atMillis} ms" }
        }
        if (snapshot.marks.isNotEmpty()) {
            lines += "marks: ${snapshot.marksSummary}"
        }
        if (snapshot.engineSamples.isNotEmpty()) {
            val last = snapshot.engineSamples.last()
            lines += "engine: ${formatMillis(last.framesPerSecond)} fps over ${last.frameCount} frames " +
                "(worst frame unavailable; the engine reports window averages)"
        }
        return lines.joinToString("\n")
    }

    /** Empties the report and stops recording; the buffer stays allocated for the next session. */
    public fun reset() {
        recording = false
        frameTimes?.fill(0f)
        frameLabels?.fill(null)
        frameIndex = 0
        measuredFrames = 0
        longTasks.clear()
        marks.clear()
        engineSamples.clear()
    }

    private companion object {
        const val NanosPerMilli: Float = 1_000_000f

        fun percentile(sorted: FloatArray, fraction: Float): Float {
            if (sorted.isEmpty()) return 0f
            val rank = ceil(sorted.size * fraction).toInt().coerceIn(1, sorted.size)
            return sorted[rank - 1]
        }

        fun formatMillis(value: Float): String {
            val rounded = kotlin.math.round(value * 10f) / 10f
            return if (rounded == rounded.toLong().toFloat()) {
                rounded.toLong().toString()
            } else {
                rounded.toString()
            }
        }
    }
}
