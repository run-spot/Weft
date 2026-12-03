package run.thespot.weft.sensor.gps

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_MEAN_RADIUS_METERS = 6_371_008.8

/**
 * Computes the great-circle distance in meters between two WGS84 coordinates using the haversine
 * formula.
 */
internal fun gpsDistanceMeters(
    latitudeA: Double,
    longitudeA: Double,
    latitudeB: Double,
    longitudeB: Double,
): Double {
    if (latitudeA == latitudeB && longitudeA == longitudeB) return 0.0
    val lat1 = latitudeA.toRadians()
    val lat2 = latitudeB.toRadians()
    val deltaLat = (latitudeB - latitudeA).toRadians()
    val deltaLon = (longitudeB - longitudeA).toRadians()

    val sinHalfLat = sin(deltaLat / 2.0)
    val sinHalfLon = sin(deltaLon / 2.0)
    val haversine = sinHalfLat * sinHalfLat + cos(lat1) * cos(lat2) * sinHalfLon * sinHalfLon
    val clamped = haversine.coerceIn(0.0, 1.0)
    val centralAngle = 2.0 * atan2(sqrt(clamped), sqrt(1.0 - clamped))
    return EARTH_MEAN_RADIUS_METERS * centralAngle
}

private fun Double.toRadians(): Double = this * PI / 180.0
