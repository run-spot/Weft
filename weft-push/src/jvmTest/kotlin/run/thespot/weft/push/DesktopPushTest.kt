package run.thespot.weft.push

import kotlinx.coroutines.runBlocking
import run.thespot.weft.core.Weft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopPushTest {
    @Test
    fun installsWithoutAStreamAndProcessesMessagesThroughSharedPolicy() = runBlocking {
        val weft = Weft {
            install(FirebasePush) {
                messageProcessor = DefaultPushMessageProcessor
                desktop.applicationName = "Weft Test"
            }
        }
        val push = weft.get<PushPlugin>()

        // The host decides whether an OS presenter exists: a desktop session reports GRANTED, a
        // headless CI machine reports UNAVAILABLE. Desktop never reports DENIED or NOT_DETERMINED
        // because it cannot query an OS-level authorization state.
        val status = push.permissionStatus()
        assertTrue(status == PushPermissionStatus.GRANTED || status == PushPermissionStatus.UNAVAILABLE, "unexpected $status")
        assertNull(push.registrationId.value)

        val display = assertIs<PushMessageDecision.Display>(
            push.process(PushRemoteMessage(title = "Hi", body = "There")),
        )
        assertEquals("Hi", display.notification.title)
        assertEquals("There", display.notification.body)

        assertEquals(PushMessageDecision.Ignore, push.process(PushRemoteMessage()))

        // Without a stream URL `register()` stays local-notification only and completes.
        push.register()
        assertNull(push.registrationId.value)
        push.unregister()
        assertNull(push.registrationId.value)
    }

    @Test
    fun sharedConfigurationCarriesDesktopAndWebBlocksOnEveryPlatform() {
        val weft = Weft {
            install(FirebasePush) {
                desktop.streamUrl = "https://push.example.test/events"
                web.vapidPublicKey = "BExampleKey"
            }
        }

        // The plugin installs on any platform; Android and iOS ignore the blocks they do not use.
        assertIs<PushPlugin>(weft.get<PushPlugin>())
    }
}
