package run.thespot.weft.sensor.gps

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import run.thespot.weft.core.Weft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DesktopGpsTest {
    @Test
    fun failsLocationUpdatesWithLocationUnavailableAndResolvesThroughWeft() = runBlocking {
        val prepared = Gps.prepare { }
        val directError = assertFailsWith<GpsException> {
            prepared.locationUpdates.first()
        }
        assertEquals(GpsFailureReason.LOCATION_UNAVAILABLE, directError.reason)

        val weft = Weft {
            install(Gps) { }
        }
        val installed = assertIs<GpsPlugin>(weft.get<GpsPlugin>())
        val installedError = assertFailsWith<GpsException> {
            installed.locationUpdates.first()
        }
        assertEquals(GpsFailureReason.LOCATION_UNAVAILABLE, installedError.reason)
    }
}
