package run.thespot.weft.map.navermap

import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.LatLng
import run.thespot.weft.core.map.LatLngBounds
import run.thespot.weft.core.map.MapCameraChangeSource
import run.thespot.weft.core.map.MapCameraSnapshot
import run.thespot.weft.core.map.MapMarkerEvent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState

/**
 * Translates decoded JavaScript bridge events into `:weft-core` map callbacks and state updates.
 *
 * Coordinates coming back from a browser gesture or partially loaded SDK may be `NaN` or out of
 * geographic bounds, so every event is validated and invalid records are dropped rather than
 * throwing during composition polling.
 */
internal class NaverMapWebSession(
    initialState: WeftMapState,
    initialCallbacks: WeftMapCallbacks,
    initialOnError: ((Throwable) -> Unit)?,
) {
    private var state: WeftMapState = initialState
    var callbacks: WeftMapCallbacks = initialCallbacks
    var onError: ((Throwable) -> Unit)? = initialOnError

    var isReady: Boolean = false
        private set

    var failure: Throwable? = null
        private set

    private var errorReported: Boolean = false

    fun update(
        state: WeftMapState,
        callbacks: WeftMapCallbacks,
        onError: ((Throwable) -> Unit)?,
    ) {
        this.state = state
        this.callbacks = callbacks
        this.onError = onError
    }

    fun handle(events: List<NaverMapWebEvent>) {
        for (event in events) {
            handleEvent(event)
        }
    }

    private fun handleEvent(event: NaverMapWebEvent) {
        when (event.type) {
            "ready" -> {
                isReady = true
                callbacks.onReady?.invoke()
            }

            "camera" -> {
                val target = validLatLng(event.lat, event.lng) ?: return
                val zoom = event.zoom?.toFloat() ?: return
                val bearing = (event.bearing ?: 0.0).toFloat()
                val tilt = (event.tilt ?: 0.0).toFloat()
                if (!zoom.isFinite() || zoom < 0f) return
                if (!bearing.isFinite()) return
                if (!tilt.isFinite() || tilt !in 0f..90f) return

                val bounds = validBounds(event.swLat, event.swLng, event.neLat, event.neLng)
                val source = if (event.source == "gesture") {
                    MapCameraChangeSource.Gesture
                } else {
                    MapCameraChangeSource.Programmatic
                }
                callbacks.onCameraChanged?.invoke(
                    MapCameraSnapshot(
                        position = CameraPosition(
                            target = target,
                            zoom = zoom,
                            bearing = bearing,
                            tilt = tilt,
                        ),
                        visibleBounds = bounds,
                        isMoving = event.moving ?: false,
                        source = source,
                    ),
                )
            }

            "tap" -> {
                val position = validLatLng(event.lat, event.lng) ?: return
                callbacks.onMapTap?.invoke(position)
            }

            "longPress" -> {
                val position = validLatLng(event.lat, event.lng) ?: return
                callbacks.onMapLongPress?.invoke(position)
            }

            "markerTap" -> {
                val markerId = event.markerId?.takeIf { it.isNotBlank() } ?: return
                val position = validLatLng(event.lat, event.lng) ?: return
                callbacks.onMarkerTap?.invoke(MapMarkerEvent(markerId = markerId, position = position))
            }

            "command" -> {
                val id = event.id ?: return
                if (event.ok == true) {
                    state.acknowledgeCameraCommand(id)
                } else if (event.ok == false) {
                    reportErrorOnce(
                        NaverMapException(
                            event.message ?: "NAVER Maps camera command $id failed.",
                        ),
                    )
                }
            }

            "error" -> {
                isReady = false
                reportErrorOnce(
                    NaverMapException(
                        event.message ?: "NAVER Maps web surface failed.",
                    ),
                )
            }

            else -> Unit
        }
    }

    private fun reportErrorOnce(error: Throwable) {
        if (failure == null) {
            failure = error
        }
        if (errorReported) return
        errorReported = true
        onError?.invoke(error)
    }

    private fun validLatLng(lat: Double?, lng: Double?): LatLng? {
        if (lat == null || lng == null) return null
        if (!lat.isFinite() || lat !in -90.0..90.0) return null
        if (!lng.isFinite() || lng !in -180.0..180.0) return null
        return LatLng(lat, lng)
    }

    private fun validBounds(
        swLat: Double?,
        swLng: Double?,
        neLat: Double?,
        neLng: Double?,
    ): LatLngBounds? {
        val sw = validLatLng(swLat, swLng) ?: return null
        val ne = validLatLng(neLat, neLng) ?: return null
        if (sw.latitude > ne.latitude) return null
        return LatLngBounds(southwest = sw, northeast = ne)
    }
}
