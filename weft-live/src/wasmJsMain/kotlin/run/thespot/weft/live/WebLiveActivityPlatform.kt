package run.thespot.weft.live

/**
 * Browser/Wasm [LiveActivityPlatform] that explicitly reports live activities as unsupported.
 *
 * Web browsers have no live-activity API, and the Notifications API is not a substitute for an
 * ongoing live surface. This implementation keeps one shared composition root compiling and fails
 * loudly instead of silently dropping progress updates; an application that wants a custom browser
 * surface injects its own [LiveActivityPlatform].
 */
public class WebLiveActivityPlatform : LiveActivityPlatform {
    /** Always reports [LiveActivityAvailability.Unsupported] on Web. */
    public override fun availability(): LiveActivityAvailability = LiveActivityAvailability.Unsupported

    /** Throws [LiveActivityException] with [LiveActivityFailureReason.Unsupported]. */
    public override suspend fun start(activity: LiveActivity): Unit = throw unsupported("start")

    /** Throws [LiveActivityException] with [LiveActivityFailureReason.Unsupported]. */
    public override suspend fun update(activity: LiveActivity): Unit = throw unsupported("update")

    /** Throws [LiveActivityException] with [LiveActivityFailureReason.Unsupported]. */
    public override suspend fun end(activity: LiveActivity): Unit = throw unsupported("end")

    private fun unsupported(operation: String): LiveActivityException = LiveActivityException(
        reason = LiveActivityFailureReason.Unsupported,
        message = "$operation is not supported on Web.",
    )
}
