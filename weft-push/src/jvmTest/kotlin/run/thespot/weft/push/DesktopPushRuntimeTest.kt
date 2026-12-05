package run.thespot.weft.push

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopPushRuntimeTest {
    private fun runtime(
        config: DesktopPushConfig = DesktopPushConfig(),
        dispatcher: RecordingDesktopNotificationDispatcher = RecordingDesktopNotificationDispatcher(),
        factory: RecordingDesktopPushBridgeFactory = RecordingDesktopPushBridgeFactory(),
    ): DesktopPushRuntime = DesktopPushRuntime(
        messageProcessor = DefaultPushMessageProcessor,
        config = config,
        dispatcher = dispatcher,
        bridgeFactory = factory,
    )

    @Test
    fun registerStartsTheBridgeOnlyWhenAStreamUrlIsConfigured() = runBlocking {
        val localFactory = RecordingDesktopPushBridgeFactory()
        val localRuntime = runtime(factory = localFactory)
        localRuntime.register()
        assertEquals(0, localFactory.started)

        val streamFactory = RecordingDesktopPushBridgeFactory()
        val streamRuntime = runtime(
            config = DesktopPushConfig(streamUrl = "https://push.example.test/events"),
            factory = streamFactory,
        )
        streamRuntime.register()
        streamRuntime.register()
        assertEquals(1, streamFactory.started)
        assertEquals("https://push.example.test/events", streamFactory.config?.streamUrl)

        streamRuntime.unregister()
        assertEquals(1, streamFactory.stopped)
        assertNull(streamRuntime.registrationId.value)
    }

    @Test
    fun streamPayloadRunsThroughTheProcessorAndIsPresented() = runBlocking {
        val dispatcher = RecordingDesktopNotificationDispatcher()
        val factory = RecordingDesktopPushBridgeFactory()
        val push = runtime(config = DesktopPushConfig(streamUrl = "https://push.example.test/events"), dispatcher = dispatcher, factory = factory)
        push.register()

        val received = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { push.notifications.first() }
        }
        factory.emit("""{"title":"Deploy","body":"Finished","route":"/runs/9","data":{"runId":"9"}}""")

        val notification = received.await()
        assertEquals("Deploy", notification.title)
        assertEquals("Finished", notification.body)
        assertEquals("/runs/9", notification.route)
        assertEquals("9", notification.data["runId"])

        withTimeout(5_000) { while (dispatcher.shown.isEmpty()) delay(10) }
        assertEquals(1, dispatcher.shown.size)
        assertEquals("Deploy", dispatcher.shown.single().title)

        push.close()
    }

    @Test
    fun payloadWithoutVisibleTextIsEmittedButNotPresented() = runBlocking {
        val dispatcher = RecordingDesktopNotificationDispatcher()
        val factory = RecordingDesktopPushBridgeFactory()
        val push = runtime(config = DesktopPushConfig(streamUrl = "https://push.example.test/events"), dispatcher = dispatcher, factory = factory)
        push.register()

        val received = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { push.notifications.first() }
        }
        factory.emit("""{"type":"sync","data":{"cursor":"42"}}""")

        val notification = received.await()
        assertNull(notification.title)
        assertEquals("42", notification.data["cursor"])

        delay(100)
        assertTrue(dispatcher.shown.isEmpty())

        push.close()
    }

    @Test
    fun nonEnvelopeTextIsIgnored() = runBlocking {
        val dispatcher = RecordingDesktopNotificationDispatcher()
        val factory = RecordingDesktopPushBridgeFactory()
        val push = runtime(config = DesktopPushConfig(streamUrl = "https://push.example.test/events"), dispatcher = dispatcher, factory = factory)
        push.register()

        factory.emit(": keep-alive")
        factory.emit("not json")
        delay(100)
        assertTrue(dispatcher.shown.isEmpty())
        assertEquals(null, push.registrationId.value)

        push.close()
    }

    @Test
    fun streamPresentationCanBeDisabled() = runBlocking {
        val dispatcher = RecordingDesktopNotificationDispatcher()
        val factory = RecordingDesktopPushBridgeFactory()
        val push = runtime(
            config = DesktopPushConfig(
                streamUrl = "https://push.example.test/events",
                presentStreamNotifications = false,
            ),
            dispatcher = dispatcher,
            factory = factory,
        )
        push.register()

        factory.emit("""{"title":"Quiet","body":"Only the flow"}""")
        delay(200)
        assertTrue(dispatcher.shown.isEmpty())

        push.close()
    }

    @Test
    fun permissionAndPresentationDelegateToTheDispatcher() = runBlocking {
        val dispatcher = RecordingDesktopNotificationDispatcher(status = PushPermissionStatus.UNAVAILABLE)
        val push = runtime(dispatcher = dispatcher)

        assertEquals(PushPermissionStatus.UNAVAILABLE, push.permissionStatus())
        dispatcher.status = PushPermissionStatus.GRANTED
        assertEquals(PushPermissionStatus.GRANTED, push.permissionStatus())

        val request = assertIs<PushMessageDecision.Display>(
            push.process(PushRemoteMessage(title = "Hi", body = "There")),
        ).notification
        push.showNotification(request)
        assertEquals(listOf(request), dispatcher.shown)

        push.cancelNotification(request.id)
        push.cancelAllNotifications()
        assertEquals(listOf(request.id), dispatcher.cancelled)
        assertEquals(1, dispatcher.cancelAllCount)

        push.close()
    }
}
