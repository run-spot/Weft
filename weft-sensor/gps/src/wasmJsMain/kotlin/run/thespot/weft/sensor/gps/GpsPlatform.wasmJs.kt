@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.sensor.gps

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

private const val POLL_INTERVAL_MILLIS = 250L
private const val GEOLOCATION_MAXIMUM_AGE_MILLIS = 0.0
private const val GEOLOCATION_TIMEOUT_MILLIS = 30_000.0

internal actual fun createGpsPlugin(distanceFilterMeters: Double): GpsPlugin =
    WebGpsPlugin(distanceFilterMeters)

/**
 * Browser/Wasm [GpsPlugin] runtime backed by the W3C Geolocation API (`navigator.geolocation`).
 *
 * Browser geolocation requires a secure context (`https` or `localhost`) and user permission. The
 * JavaScript side stores watch updates in a session registry on `globalThis.__weftGps`, and this
 * cold [Flow] polls every 250 ms, enforces [distanceFilterMeters] client-side using
 * [gpsDistanceMeters], and clears the browser watch when collection is cancelled.
 */
private class WebGpsPlugin(
    private val distanceFilterMeters: Double,
) : GpsPlugin {
    override val locationUpdates: Flow<GpsLocation> = flow {
        val token = try {
            jsGeolocationStart(
                maximumAgeMillis = GEOLOCATION_MAXIMUM_AGE_MILLIS,
                timeoutMillis = GEOLOCATION_TIMEOUT_MILLIS,
            )
        } catch (_: Throwable) {
            ""
        }
        if (token.isEmpty()) {
            throw GpsException(
                reason = GpsFailureReason.PLATFORM_NOT_INITIALIZED,
                message = "Browser navigator.geolocation is unavailable; Web location needs a secure context (https or localhost).",
            )
        }

        var lastEmitted: GpsLocation? = null
        try {
            while (true) {
                delay(POLL_INTERVAL_MILLIS)
                val line = jsGeolocationPoll(token)
                when {
                    line.isEmpty() -> continue
                    line == "closed" -> throw GpsException(
                        reason = GpsFailureReason.PLATFORM_FAILURE,
                        message = "Browser geolocation watch session closed unexpectedly.",
                    )
                    line.startsWith("p|") -> {
                        val location = parseWebGpsLocation(line.substring(2)) ?: continue
                        val previous = lastEmitted
                        val shouldEmit = previous == null ||
                            distanceFilterMeters <= 0.0 ||
                            gpsDistanceMeters(
                                latitudeA = previous.latitude,
                                longitudeA = previous.longitude,
                                latitudeB = location.latitude,
                                longitudeB = location.longitude,
                            ) >= distanceFilterMeters
                        if (shouldEmit) {
                            lastEmitted = location
                            emit(location)
                        }
                    }
                    line.startsWith("e|") -> {
                        throw webGeolocationError(line.substring(2).toIntOrNull())
                    }
                }
            }
        } finally {
            runCatching { jsGeolocationStop(token) }
        }
    }
}

private fun webGeolocationError(code: Int?): GpsException = when (code) {
    1 -> GpsException(
        reason = GpsFailureReason.PERMISSION_REQUIRED,
        message = "Browser geolocation permission was denied; grant location access for this origin before collecting updates.",
    )
    2 -> GpsException(
        reason = GpsFailureReason.LOCATION_UNAVAILABLE,
        message = "Browser geolocation could not determine the current device position.",
    )
    3 -> GpsException(
        reason = GpsFailureReason.PLATFORM_FAILURE,
        message = "Browser geolocation timed out while waiting for a position fix.",
    )
    else -> GpsException(
        reason = GpsFailureReason.PLATFORM_FAILURE,
        message = "Browser geolocation failed with error code ${code ?: "unknown"}.",
    )
}

private fun parseWebGpsLocation(payload: String): GpsLocation? {
    val parts = payload.split('|')
    if (parts.size != 8) return null
    val latitude = parts[0].toFiniteDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
    val longitude = parts[1].toFiniteDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
    val altitude = parts[2].toFiniteDoubleOrNull()
    val horizontalAccuracy = parts[3].toFiniteDoubleOrNull()?.takeIf { it >= 0.0 }
    val verticalAccuracy = parts[4].toFiniteDoubleOrNull()?.takeIf { it >= 0.0 }
    val speed = parts[5].toFiniteDoubleOrNull()?.takeIf { it >= 0.0 }
    val heading = parts[6].toFiniteDoubleOrNull()?.normalizeBearing()
    val timestampMillis = parts[7].toFiniteDoubleOrNull()?.toLong()?.coerceAtLeast(0L) ?: 0L
    return GpsLocation(
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = altitude,
        horizontalAccuracyMeters = horizontalAccuracy,
        verticalAccuracyMeters = verticalAccuracy,
        speedMetersPerSecond = speed,
        bearingDegrees = heading,
        timestampMillis = timestampMillis,
    )
}

private fun String.toFiniteDoubleOrNull(): Double? =
    if (isEmpty()) null else toDoubleOrNull()?.takeIf(Double::isFinite)

private fun Double.normalizeBearing(): Double {
    val normalized = ((this % 360.0) + 360.0) % 360.0
    return if (normalized < 0.0 || normalized >= 360.0) 0.0 else normalized
}

private fun jsGeolocationStart(maximumAgeMillis: Double, timeoutMillis: Double): String = js(
    """
    (() => {
        if (
            typeof navigator === 'undefined' ||
            !navigator.geolocation ||
            typeof navigator.geolocation.watchPosition !== 'function'
        ) {
            return '';
        }
        const reg = globalThis.__weftGps || (globalThis.__weftGps = { next: 1, sessions: {} });
        const token = String(reg.next++);
        const session = { watchId: null, latestPosition: null, latestError: null };
        reg.sessions[token] = session;
        const num = (v) => (typeof v === 'number' && Number.isFinite(v) ? String(v) : '');
        try {
            session.watchId = navigator.geolocation.watchPosition(
                (pos) => {
                    const c = pos && pos.coords ? pos.coords : {};
                    session.latestPosition = [
                        num(c.latitude),
                        num(c.longitude),
                        num(c.altitude),
                        num(c.accuracy),
                        num(c.altitudeAccuracy),
                        num(c.speed),
                        num(c.heading),
                        num(pos ? pos.timestamp : NaN),
                    ].join('|');
                },
                (err) => {
                    session.latestError = err && typeof err.code === 'number' ? String(err.code) : '0';
                },
                {
                    enableHighAccuracy: true,
                    maximumAge: maximumAgeMillis,
                    timeout: timeoutMillis,
                },
            );
            return token;
        } catch (_e) {
            delete reg.sessions[token];
            return '';
        }
    })()
    """,
)

private fun jsGeolocationPoll(token: String): String = js(
    """
    (() => {
        const reg = globalThis.__weftGps;
        if (!reg || !reg.sessions || !Object.prototype.hasOwnProperty.call(reg.sessions, token)) {
            return 'closed';
        }
        const session = reg.sessions[token];
        if (session.latestPosition !== null) {
            const pos = session.latestPosition;
            session.latestPosition = null;
            return 'p|' + pos;
        }
        if (session.latestError !== null) {
            const code = session.latestError;
            session.latestError = null;
            return 'e|' + code;
        }
        return '';
    })()
    """,
)

private fun jsGeolocationStop(token: String): Unit = js(
    """
    (() => {
        const reg = globalThis.__weftGps;
        if (!reg || !reg.sessions || !Object.prototype.hasOwnProperty.call(reg.sessions, token)) {
            return;
        }
        const session = reg.sessions[token];
        delete reg.sessions[token];
        if (
            session &&
            session.watchId !== null &&
            typeof navigator !== 'undefined' &&
            navigator.geolocation &&
            typeof navigator.geolocation.clearWatch === 'function'
        ) {
            try {
                navigator.geolocation.clearWatch(session.watchId);
            } catch (_e) {
                // Ignore cleanup failures when tearing down the watch.
            }
        }
    })()
    """,
)
