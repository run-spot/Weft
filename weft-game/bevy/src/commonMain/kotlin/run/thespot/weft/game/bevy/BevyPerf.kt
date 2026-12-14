package run.thespot.weft.game.bevy

import run.thespot.weft.core.performance.WeftPerfReport

/**
 * Feeds the engine's last tick into an app-wide [WeftPerfReport].
 *
 * The engine reports a window average every half second, not a per-frame time, so the report keeps
 * the value as a [run.thespot.weft.core.performance.WeftPerfSource.Sampled] sample: the number joins
 * the app's other measurements in one summary, and the snapshot keeps
 * `worstFrameAvailable = false` for it rather than inventing a worst frame from an average. An engine
 * sample before the first tick is ignored.
 *
 * @param stats the value [BevyRuntime.frameStats] currently holds.
 */
public fun WeftPerfReport.recordEngineStats(stats: BevyFrameStats) {
    if (!stats.hasReported) return
    recordEngineSample(stats.framesPerSecond, stats.frameCount)
}
