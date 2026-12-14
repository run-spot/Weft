package run.thespot.weft.core.performance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The report's contract: off by default, worst frame before averages, honest about sources that
 * report only averages, and cheap when disabled.
 *
 * Every test builds the report with a fake millisecond clock so marks and long tasks carry exact
 * timestamps.
 */
class WeftPerfReportTest {
    @Test
    fun recordingIsOffByDefaultAndKeepsNothing() {
        var now = 0L
        val report = report(now = { now })

        report.frame(16_000_000)
        report.longTask("decode thumbnails", 80_000_000)
        now = 10
        report.recordEngineSample(60f, 600)

        val snapshot = report.snapshot()
        assertEquals(0, snapshot.frameCount)
        assertFalse(snapshot.worstFrameAvailable)
        assertEquals(0f, snapshot.worstFrameMillis)
        assertTrue(snapshot.longTasks.isEmpty())
        assertTrue(snapshot.engineSamples.isEmpty())
        assertTrue(snapshot.sources.isEmpty())
        assertEquals("frames: none measured", report.summary())
    }

    @Test
    fun theWorstFrameAndTheTailComeFromMeasuredFrames() {
        val report = report()
        report.recording = true

        listOf(8, 10, 12, 16, 60).forEach { millis -> report.frame(millis * NanosPerMilli) }

        val snapshot = report.snapshot()
        assertEquals(5, snapshot.frameCount)
        assertTrue(snapshot.worstFrameAvailable)
        assertEquals(60f, snapshot.worstFrameMillis)
        assertEquals(12f, snapshot.p50FrameMillis)
        // Nearest rank over five frames: the 95th and 99th percentile are both the worst frame.
        assertEquals(60f, snapshot.p95FrameMillis)
        assertEquals(60f, snapshot.p99FrameMillis)
        assertEquals(21.2f, snapshot.meanFrameMillis)
        assertEquals(setOf(WeftPerfSource.Measured), snapshot.sources)
    }

    @Test
    fun theRingBufferKeepsTheNewestFrames() {
        val report = report(capacity = 3)
        report.recording = true

        listOf(10, 20, 30, 40).forEach { millis -> report.frame(millis * NanosPerMilli) }

        val snapshot = report.snapshot()
        assertEquals(3, snapshot.frameCount)
        assertEquals(40f, snapshot.worstFrameMillis)
        assertEquals(30f, snapshot.meanFrameMillis)
        assertEquals(30f, snapshot.p50FrameMillis)
    }

    @Test
    fun longTasksBelowTheThresholdAreDropped() {
        var now = 0L
        val report = report(longTaskThresholdMillis = 50, now = { now })
        report.recording = true

        report.longTask("small", 40 * NanosPerMilli)
        now = 120
        report.longTask("at the threshold", 50 * NanosPerMilli)
        now = 300
        report.longTask("scene build", 300 * NanosPerMilli)

        val tasks = report.snapshot().longTasks
        assertEquals(listOf("at the threshold", "scene build"), tasks.map { it.label })
        assertEquals(listOf(120L, 300L), tasks.map { it.atMillis })
        assertEquals(300f, tasks.last().durationMillis)
    }

    @Test
    fun marksAreKeptWithoutFrameRecording() {
        var now = 0L
        val report = report(now = { now })

        report.mark("process-start")
        now = 812
        report.mark("first-frame")

        val snapshot = report.snapshot()
        assertEquals(listOf("process-start", "first-frame"), snapshot.marks.map { it.name })
        assertEquals(listOf(0L, 812L), snapshot.marks.map { it.atMillis })
        assertFalse(snapshot.worstFrameAvailable)
    }

    @Test
    fun anEngineSampleNeverClaimsAWorstFrame() {
        var now = 0L
        val report = report(now = { now })
        report.recording = true

        now = 500
        report.recordEngineSample(framesPerSecond = 50f, frameCount = 250)

        val snapshot = report.snapshot()
        assertEquals(setOf(WeftPerfSource.Sampled), snapshot.sources)
        assertFalse(snapshot.worstFrameAvailable)
        assertEquals(0f, snapshot.worstFrameMillis)
        val sample = snapshot.engineSamples.single()
        assertEquals(50f, sample.framesPerSecond)
        assertEquals(250L, sample.frameCount)
        assertEquals(20f, sample.meanFrameMillis)
        assertTrue(report.summary().contains("worst frame unavailable"))
    }

    @Test
    fun theSummaryLeadsWithTheWorstFrame() {
        var now = 0L
        val report = report(now = { now })
        report.recording = true

        report.mark("process-start")
        report.frame(34_000_000)
        now = 40
        report.longTask("build scene", 300 * NanosPerMilli)

        val summary = report.summary()

        assertTrue(summary.startsWith("frames: 1 measured, worst 34 ms"))
        assertTrue(summary.contains("long tasks (>=50 ms): build scene 300 ms at 40 ms"))
        assertTrue(summary.contains("marks: process-start at 0 ms"))
    }

    @Test
    fun resetStopsRecordingAndClearsWhatWasCollected() {
        val report = report()
        report.recording = true
        report.frame(16 * NanosPerMilli)
        report.mark("process-start")

        report.reset()

        assertFalse(report.recording)
        val snapshot = report.snapshot()
        assertEquals(0, snapshot.frameCount)
        assertTrue(snapshot.marks.isEmpty())
    }

    private fun report(
        capacity: Int = 240,
        longTaskThresholdMillis: Long = 50,
        now: () -> Long = { 0L },
    ): WeftPerfReport = WeftPerfReport(
        capacity = capacity,
        longTaskThresholdMillis = longTaskThresholdMillis,
        nowMillis = now,
    )

    private companion object {
        const val NanosPerMilli: Long = 1_000_000L
    }
}
