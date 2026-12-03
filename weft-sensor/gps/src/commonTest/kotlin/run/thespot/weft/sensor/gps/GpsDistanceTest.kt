package run.thespot.weft.sensor.gps

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GpsDistanceTest {
    @Test
    fun samePointHasZeroDistance() {
        assertEquals(0.0, gpsDistanceMeters(37.5665, 126.9780, 37.5665, 126.9780))
    }

    @Test
    fun oneDegreeOfLatitudeNearEquatorIsAbout111Point19Km() {
        val distance = gpsDistanceMeters(0.0, 0.0, 1.0, 0.0)
        assertTrue(
            abs(distance - 111_195.0) <= 1_000.0,
            "Expected ~111.19 km for 1 degree of latitude, got $distance m",
        )
    }

    @Test
    fun oneDegreeOfLongitudeAtEquatorIsAbout111Point19Km() {
        val distance = gpsDistanceMeters(0.0, 0.0, 0.0, 1.0)
        assertTrue(
            abs(distance - 111_195.0) <= 1_000.0,
            "Expected ~111.19 km for 1 degree of longitude at equator, got $distance m",
        )
    }

    @Test
    fun distanceIsSymmetric() {
        val forward = gpsDistanceMeters(37.5665, 126.9780, 35.1796, 129.0756)
        val reverse = gpsDistanceMeters(35.1796, 129.0756, 37.5665, 126.9780)
        assertEquals(forward, reverse, 1e-6)
    }

    @Test
    fun seoulToBusanIsAbout325Km() {
        val distance = gpsDistanceMeters(37.5665, 126.9780, 35.1796, 129.0756)
        assertTrue(
            abs(distance - 325_000.0) <= 15_000.0,
            "Expected ~325 km between Seoul and Busan, got $distance m",
        )
    }
}
