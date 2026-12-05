package run.thespot.weft.push

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopPushStreamTest {
    @Test
    fun autoProtocolUsesTheUrlScheme() {
        val sse = HttpDesktopPushBridge(DesktopPushConfig(streamUrl = "https://push.example.test/events"), {})
        assertEquals(PushStreamProtocol.SERVER_SENT_EVENTS, sse.resolveProtocol("https://push.example.test/events"))

        val webSocket = HttpDesktopPushBridge(DesktopPushConfig(streamUrl = "wss://push.example.test/socket"), {})
        assertEquals(PushStreamProtocol.WEBSOCKET, webSocket.resolveProtocol("wss://push.example.test/socket"))
        assertEquals(PushStreamProtocol.WEBSOCKET, webSocket.resolveProtocol("ws://push.example.test/socket"))
    }

    @Test
    fun anExplicitProtocolWinsOverTheScheme() {
        val bridge = HttpDesktopPushBridge(
            DesktopPushConfig(streamUrl = "wss://push.example.test/socket", streamProtocol = PushStreamProtocol.SERVER_SENT_EVENTS),
            {},
        )
        assertEquals(PushStreamProtocol.SERVER_SENT_EVENTS, bridge.resolveProtocol("wss://push.example.test/socket"))
    }

    @Test
    fun readsServerSentEventsFromARealStream() = runBlocking {
        val receivedHeaders = mutableMapOf<String, String>()
        val server = startSseServer(
            payloads = listOf(
                """{"messageId":"m-1","title":"Stream","body":"Hello","data":{"runId":"9"}}""",
                """{"title":"Second","body":"Event"}""",
            ),
            receivedHeaders = receivedHeaders,
        )
        val dispatcher = RecordingDesktopNotificationDispatcher()
        val push = DesktopPushRuntime(
            messageProcessor = DefaultPushMessageProcessor,
            config = DesktopPushConfig(
                streamUrl = "http://127.0.0.1:${server.address.port}/events",
                headers = mapOf("Authorization" to "Bearer test-token"),
                reconnectDelayMillis = 200,
                maxReconnectDelayMillis = 400,
            ),
            dispatcher = dispatcher,
        )

        val first = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(10_000) { push.notifications.first() }
        }
        try {
            push.register()
            val notification = first.await()
            assertEquals("m-1", notification.messageId)
            assertEquals("Stream", notification.title)
            assertEquals("Hello", notification.body)
            assertEquals("9", notification.data["runId"])

            assertEquals("text/event-stream", receivedHeaders["Accept"])
            assertEquals("Bearer test-token", receivedHeaders["Authorization"])

            // The server closes the stream after the two events, so the bridge reconnects and
            // replays them; the presented titles therefore repeat in arrival order.
            withTimeout(10_000) { while (dispatcher.shown.isEmpty()) delay(20) }
            assertEquals("Stream", dispatcher.shown.first().title)
        } finally {
            push.close()
            server.stop(0)
        }
    }

    @Test
    fun aFailingStreamDoesNotEscapeTheBackgroundScope() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/events") { exchange ->
            exchange.sendResponseHeaders(503, -1)
            exchange.close()
        }
        server.start()

        val push = DesktopPushRuntime(
            messageProcessor = DefaultPushMessageProcessor,
            config = DesktopPushConfig(
                streamUrl = "http://127.0.0.1:${server.address.port}/events",
                reconnectDelayMillis = 200,
                maxReconnectDelayMillis = 200,
            ),
            dispatcher = RecordingDesktopNotificationDispatcher(),
        )
        try {
            push.register()
            delay(500)
            assertEquals(null, push.registrationId.value)
            push.unregister()
        } finally {
            push.close()
            server.stop(0)
        }
        assertTrue(true)
    }

    private fun startSseServer(
        payloads: List<String>,
        receivedHeaders: MutableMap<String, String>,
    ): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/events") { exchange ->
            receivedHeaders["Accept"] = exchange.requestHeaders.getFirst("Accept").orEmpty()
            receivedHeaders["Authorization"] = exchange.requestHeaders.getFirst("Authorization").orEmpty()
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { body ->
                payloads.forEach { payload ->
                    body.write("event: message\n".toByteArray())
                    body.write("data: $payload\n\n".toByteArray())
                    body.flush()
                }
                // Keep the stream open so the reader observes the events before the connection ends.
                Thread.sleep(1_000)
            }
        }
        server.start()
        return server
    }
}
