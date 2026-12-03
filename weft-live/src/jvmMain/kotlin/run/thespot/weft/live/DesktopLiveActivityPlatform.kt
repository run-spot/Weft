package run.thespot.weft.live

/**
 * Desktop JVM [LiveActivityPlatform] that explicitly reports live activities as unsupported.
 *
 * Desktop operating systems have no live-activity surface equivalent to Android Ongoing/Live
 * Update notifications or Apple ActivityKit. This implementation keeps one shared composition root
 * compiling and fails loudly instead of silently dropping progress updates; an application that
 * wants a desktop surface injects its own [LiveActivityPlatform].
 */
public class DesktopLiveActivityPlatform : LiveActivityPlatform {
    /** Always reports [LiveActivityAvailability.Unsupported] on Desktop. */
    public override fun availability(): LiveActivityAvailability = LiveActivityAvailability.Unsupported

    /** Throws [LiveActivityException] with [LiveActivityFailureReason.Unsupported]. */
    public override suspend fun start(activity: LiveActivity): Unit = throw unsupported("start")

    /** Throws [LiveActivityException] with [LiveActivityFailureReason.Unsupported]. */
    public override suspend fun update(activity: LiveActivity): Unit = throw unsupported("update")

    /** Throws [LiveActivityException] with [LiveActivityFailureReason.Unsupported]. */
    public override suspend fun end(activity: LiveActivity): Unit = throw unsupported("end")

    private fun unsupported(operation: String): LiveActivityException = LiveActivityException(
        reason = LiveActivityFailureReason.Unsupported,
        message = "$operation is not supported on Desktop.",
    )
}
