package run.thespot.weft.game.bevy

/**
 * Frame statistics the Bevy runtime reports while it runs.
 *
 * The Weft game contract deliberately exposes only the lifecycle and the message channel, so an
 * engine that measures its own loop publishes the numbers beside the contract instead of flooding
 * `WeftGameController.messages` with one record per half second. A HUD reads
 * [BevyRuntime.frameStats]; the value is a snapshot of the last tick the native loop sent, not a
 * per-frame stream.
 *
 * @param framesPerSecond frames the loop drew in the last reporting window, or `0` before the first
 *   tick.
 * @param frameCount frames the loop has drawn since the surface was created.
 */
public data class BevyFrameStats(
    public val framesPerSecond: Float,
    public val frameCount: Long,
) {
    /** True once the loop has reported at least one frame. */
    public val hasReported: Boolean get() = frameCount > 0L

    public companion object {
        /** Value [BevyRuntime.frameStats] holds before the loop reports its first tick. */
        public val Unreported: BevyFrameStats = BevyFrameStats(framesPerSecond = 0f, frameCount = 0L)
    }
}
