package run.thespot.weft.push

import kotlinx.coroutines.runBlocking
import run.thespot.weft.core.Weft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class DesktopPushTest {
    @Test
    fun reportsUnavailablePermissionAndProcessesMessagesThroughSharedPolicy() = runBlocking {
        val weft = Weft {
            install(FirebasePush) {
                messageProcessor = DefaultPushMessageProcessor
            }
        }
        val push = weft.get<PushPlugin>()

        assertEquals(PushPermissionStatus.UNAVAILABLE, push.permissionStatus())
        assertNull(push.registrationId.value)

        val display = assertIs<PushMessageDecision.Display>(
            push.process(PushRemoteMessage(title = "Hi", body = "There")),
        )
        assertEquals("Hi", display.notification.title)
        assertEquals("There", display.notification.body)

        assertEquals(PushMessageDecision.Ignore, push.process(PushRemoteMessage()))

        push.register()
        push.unregister()
        assertNull(push.registrationId.value)
    }
}
