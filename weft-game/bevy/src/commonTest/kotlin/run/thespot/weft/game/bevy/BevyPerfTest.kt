package run.thespot.weft.game.bevy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import run.thespot.weft.core.performance.WeftPerfReport
import run.thespot.weft.core.performance.WeftPerfSource

/**
 * The engine's window average joins the app-wide report as a sampled value, and the report never
 * turns it into a worst frame.
 */
class BevyPerfTest {
    @Test
    fun theEngineTickBecomesASampledEntry() {
        val report = WeftPerfReport(capacity = 8, longTaskThresholdMillis = 50)
        report.recording = true

        report.recordEngineStats(BevyFrameStats(framesPerSecond = 60f, frameCount = 120))

        val snapshot = report.snapshot()
        assertEquals(setOf(WeftPerfSource.Sampled), snapshot.sources)
        assertFalse(snapshot.worstFrameAvailable)
        assertEquals(60f, snapshot.engineSamples.single().framesPerSecond)
        assertEquals(120L, snapshot.engineSamples.single().frameCount)
        assertTrue(report.summary().contains("worst frame unavailable"))
    }

    @Test
    fun anUnreportedEngineAddsNothing() {
        val report = WeftPerfReport(capacity = 8, longTaskThresholdMillis = 50)
        report.recording = true

        report.recordEngineStats(BevyFrameStats.Unreported)

        assertTrue(report.snapshot().engineSamples.isEmpty())
    }
}
