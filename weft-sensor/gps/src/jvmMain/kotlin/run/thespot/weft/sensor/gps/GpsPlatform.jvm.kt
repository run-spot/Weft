package run.thespot.weft.sensor.gps

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

@Suppress("UNUSED_PARAMETER")
internal actual fun createGpsPlugin(distanceFilterMeters: Double): GpsPlugin = DesktopGpsPlugin()

/**
 * Desktop JVM [GpsPlugin] runtime for builds that include `weft-gps` in a shared composition root.
 *
 * Desktop JVM provides no standard operating-system location service, so collecting
 * [locationUpdates] fails immediately with [GpsFailureReason.LOCATION_UNAVAILABLE] instead of
 * emitting fabricated coordinates.
 */
private class DesktopGpsPlugin : GpsPlugin {
    override val locationUpdates: Flow<GpsLocation> = flow {
        throw GpsException(
            reason = GpsFailureReason.LOCATION_UNAVAILABLE,
            message = "Desktop JVM has no OS location service; weft-gps supports Android, iOS, and Web.",
        )
    }
}
