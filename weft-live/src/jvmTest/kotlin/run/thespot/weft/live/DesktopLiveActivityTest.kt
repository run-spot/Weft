package run.thespot.weft.live

import kotlinx.coroutines.runBlocking
import run.thespot.weft.core.Weft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DesktopLiveActivityTest {
    @Test
    fun reportsUnsupportedAvailabilityAndRejectsLifecycleCalls() = runBlocking {
        val desktopPlatform = DesktopLiveActivityPlatform()
        assertEquals(LiveActivityAvailability.Unsupported, desktopPlatform.availability())

        val directStart = assertFailsWith<LiveActivityException> {
            desktopPlatform.start(LiveActivity(id = "run-1", title = "Drive"))
        }
        assertEquals(LiveActivityFailureReason.Unsupported, directStart.reason)

        val directUpdate = assertFailsWith<LiveActivityException> {
            desktopPlatform.update(LiveActivity(id = "run-1", title = "Drive"))
        }
        assertEquals(LiveActivityFailureReason.Unsupported, directUpdate.reason)

        val directEnd = assertFailsWith<LiveActivityException> {
            desktopPlatform.end(LiveActivity(id = "run-1", title = "Drive", status = LiveActivityStatus.Completed))
        }
        assertEquals(LiveActivityFailureReason.Unsupported, directEnd.reason)

        val plugin = Weft {
            install(WeftLive) {
                platform = desktopPlatform
            }
        }.get<LiveActivityPlugin>()

        assertEquals(LiveActivityAvailability.Unsupported, plugin.availability())
        val installedStart = assertFailsWith<LiveActivityException> {
            plugin.start(LiveActivity(id = "run-1", title = "Drive"))
        }
        assertEquals(LiveActivityFailureReason.Unsupported, installedStart.reason)
    }
}
