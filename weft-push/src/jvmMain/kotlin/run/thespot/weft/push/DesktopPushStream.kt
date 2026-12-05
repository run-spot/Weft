package run.thespot.weft.push

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.WebSocket
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Creates the remote bridge for one configured runtime; tests substitute a controllable bridge. */
internal fun interface DesktopPushBridgeFactory {
    fun create(config: DesktopPushConfig, onPayload: suspend (String) -> Unit): DesktopPushBridge
}

/** A background remote-push connection that the runtime starts in `register()` and stops in `unregister()`. */
internal interface DesktopPushBridge {
    fun start(scope: CoroutineScope)

    fun stop()
}

internal object HttpDesktopPushBridgeFactory : DesktopPushBridgeFactory {
    override fun create(config: DesktopPushConfig, onPayload: suspend (String) -> Unit): DesktopPushBridge =
        HttpDesktopPushBridge(config, onPayload)
}

/**
 * Connects the configured stream URL with the JDK HTTP client and forwards each notification
 * envelope to the runtime.
 *
 * `Server-Sent Events` is the default because it survives proxies with a plain HTTP response and
 * needs no upgrade handshake; a `ws://`/`wss://` URL (or [DesktopPushConfig.streamProtocol]) uses
 * WebSocket instead, where the server wants full duplex. Both transports are reconnected with an
 * exponential backoff from [DesktopPushConfig.reconnectDelayMillis] up to
 * [DesktopPushConfig.maxReconnectDelayMillis]. `weft-push` sends nothing upstream; it only reads
 * what the application server publishes.
 */
internal class HttpDesktopPushBridge(
    private val config: DesktopPushConfig,
    private val onPayload: suspend (String) -> Unit,
    private val clientFactory: () -> HttpClient = {
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build()
    },
) : DesktopPushBridge {
    private val running = AtomicBoolean(false)
    private var job: Job? = null
    private var scope: CoroutineScope? = null

    @Volatile
    private var openStream: InputStream? = null

    @Volatile
    private var openSocket: WebSocket? = null

    override fun start(scope: CoroutineScope) {
        this.scope = scope
        if (!running.compareAndSet(false, true)) return
        job = scope.launch { reconnectLoop() }
    }

    override fun stop() {
        if (!running.compareAndSet(true, false)) return
        job?.cancel()
        job = null
        runCatching { openStream?.close() }
        openStream = null
        openSocket?.let { socket -> runCatching { socket.abort() } }
        openSocket = null
    }

    /** Protocol used for [url]: `AUTO` reads the URL scheme. */
    internal fun resolveProtocol(url: String): PushStreamProtocol = when (config.streamProtocol) {
        PushStreamProtocol.AUTO -> when {
            url.startsWith("ws://", ignoreCase = true) -> PushStreamProtocol.WEBSOCKET
            url.startsWith("wss://", ignoreCase = true) -> PushStreamProtocol.WEBSOCKET
            else -> PushStreamProtocol.SERVER_SENT_EVENTS
        }

        else -> config.streamProtocol
    }

    private suspend fun reconnectLoop() {
        val baseDelay = config.reconnectDelayMillis.coerceAtLeast(MINIMUM_RECONNECT_DELAY_MILLIS)
        val maximumDelay = config.maxReconnectDelayMillis.coerceAtLeast(baseDelay)
        var delayMillis = baseDelay
        while (currentCoroutineContext().isActive && running.get()) {
            val failure = runCatching { openConnection() }.exceptionOrNull()
            if (failure is CancellationException) throw failure
            if (!running.get()) break
            delay(delayMillis)
            delayMillis = (delayMillis * 2).coerceAtMost(maximumDelay)
        }
    }

    private suspend fun openConnection() {
        val url = config.streamUrl?.takeIf { it.isNotBlank() } ?: return
        when (resolveProtocol(url)) {
            PushStreamProtocol.WEBSOCKET -> openWebSocket(url)
            else -> openServerSentEvents(url)
        }
    }

    private suspend fun openServerSentEvents(url: String) {
        val requestBuilder = HttpRequest.newBuilder(URI(url))
            .header("Accept", "text/event-stream")
            .header("Cache-Control", "no-cache")
            .GET()
        config.headers.forEach { (name, value) -> requestBuilder.header(name, value) }

        val response = clientFactory().send(requestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() !in 200..299) {
            runCatching { response.body().close() }
            throw PushException("Desktop push stream answered HTTP ${response.statusCode()}.")
        }

        val stream = response.body()
        openStream = stream
        try {
            stream.bufferedReader().use { reader ->
                val accumulator = SseEventAccumulator()
                while (true) {
                    val line = reader.readLine() ?: break
                    val payload = accumulator.append(line) ?: continue
                    onPayload(payload)
                }
            }
        } finally {
            openStream = null
        }
    }

    private suspend fun openWebSocket(url: String) {
        val closed = CompletableDeferred<Throwable?>()
        val listener = object : WebSocket.Listener {
            private val text = StringBuilder()

            override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
                text.append(data)
                if (last) {
                    val payload = text.toString()
                    text.clear()
                    val targetScope = scope
                    if (payload.isNotBlank() && targetScope != null) {
                        targetScope.launch { onPayloadIgnoringFailure(payload) }
                    }
                }
                webSocket.request(1)
                return null
            }

            override fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletionStage<*>? {
                closed.complete(null)
                return null
            }

            override fun onError(webSocket: WebSocket, error: Throwable) {
                closed.complete(error)
            }
        }

        val builder = clientFactory().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(20))
        config.headers.forEach { (name, value) -> builder.header(name, value) }
        val socket = builder.buildAsync(URI(url), listener).awaitCompletion()
        openSocket = socket
        try {
            val error = closed.await()
            if (error != null) {
                throw PushException("Desktop push WebSocket failed: ${error.message ?: error::class.simpleName}.")
            }
        } finally {
            openSocket = null
            runCatching { socket.abort() }
        }
    }

    private suspend fun onPayloadIgnoringFailure(payload: String) {
        runCatching { onPayload(payload) }
    }

    private companion object {
        const val MINIMUM_RECONNECT_DELAY_MILLIS = 250L
    }
}

private suspend fun <T> CompletableFuture<T>.awaitCompletion(): T = suspendCancellableCoroutine { continuation ->
    whenComplete { value, error ->
        if (!continuation.isActive) return@whenComplete
        if (error != null) {
            continuation.resumeWithException(error)
        } else {
            continuation.resume(value)
        }
    }
    continuation.invokeOnCancellation { cancel(true) }
}
