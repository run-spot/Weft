@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.push

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import run.thespot.weft.core.Weft

internal actual fun createFirebasePushPlugin(config: FirebasePushConfig): PushPlugin =
    WebPushRuntime(config.messageProcessor, config.web)

@Suppress("UNUSED_PARAMETER")
internal actual fun installFirebasePush(plugin: PushPlugin, scope: Weft): Unit = Unit

internal actual suspend fun showPlatformPushNotification(notification: PushNotificationRequest) {
    installWebPushRuntime()
    webPushShow(
        id = notification.id,
        title = notification.title.orEmpty(),
        body = notification.body.orEmpty(),
        route = notification.route.orEmpty(),
        dataJson = PushPayloadCodec.encodeData(notification.data),
        silent = !notification.soundEnabled,
    )
}

internal actual suspend fun cancelPlatformPushNotification(id: String) {
    installWebPushRuntime()
    webPushCancel(id)
}

internal actual suspend fun cancelAllPlatformPushNotifications() {
    installWebPushRuntime()
    webPushCancelAll()
}

/** A notification the user selected in the browser, delivered by the push service worker. */
public data class WebPushClick(
    /** App route that the notification carried, when the sender supplied one. */
    public val route: String? = null,
    /** Notification identifier, which matches [PushNotificationRequest.id] for local notifications. */
    public val messageId: String? = null,
    /** Custom string fields that the sender attached to the notification. */
    public val data: Map<String, String> = emptyMap(),
)

/** The browser's Push API subscription that the application server targets. */
public data class WebPushSubscription(
    /** Push service endpoint; a server POSTs the encrypted payload here with VAPID credentials. */
    public val endpoint: String,
    /** Base64 URL-safe public key the server encrypts the payload for, when the browser exposes it. */
    public val p256dhKey: String? = null,
    /** Base64 URL-safe authentication secret the server uses with [p256dhKey]. */
    public val authSecret: String? = null,
)

/**
 * Requests browser notification permission.
 *
 * Browsers only show the prompt inside a user gesture, so call this directly from the app's
 * permission UI (a button press) rather than from `LaunchedEffect` work. A denied answer can only
 * be changed in the browser's site settings; the returned status reports what the browser decided,
 * including [PushPermissionStatus.DENIED] and [PushPermissionStatus.NOT_DETERMINED] when the prompt
 * could not be shown.
 */
public suspend fun FirebasePush.requestNotificationPermission(): PushPermissionStatus {
    installWebPushRuntime()
    if (!webPushSupported()) return PushPermissionStatus.UNAVAILABLE

    val current = webPushPermission()
    if (current != "default") return permissionStatusFromBrowser(current)

    webPushRequestPermission()
    val resolved = withTimeoutOrNull(PERMISSION_TIMEOUT_MILLIS) {
        var permission = webPushPermission()
        while (permission == "default") {
            delay(STATE_POLL_MILLIS)
            permission = webPushPermission()
        }
        permission
    } ?: webPushPermission()
    return permissionStatusFromBrowser(resolved)
}

/**
 * Returns the live Web Push subscription, or `null` when this page has not subscribed.
 *
 * [PushRegistrationId] carries only the endpoint because the contract is platform-neutral; a push
 * server also needs the encryption keys, which arrive here.
 */
public suspend fun FirebasePush.webPushSubscription(): WebPushSubscription? {
    installWebPushRuntime()
    if (!webPushSupported()) return null
    val state = readBrowserState()
    if (state.endpoint.isBlank()) return null
    return WebPushSubscription(
        endpoint = state.endpoint,
        p256dhKey = state.p256dh.takeIf(String::isNotBlank),
        authSecret = state.auth.takeIf(String::isNotBlank),
    )
}

/**
 * Reads the route of a push notification that opened this page.
 *
 * A notification click opens `/` with `?weft.push.route=<route>` when no page was open, so a cold
 * start can navigate to the route the notification carried.
 */
public fun FirebasePush.webPushLaunchRoute(): String? {
    installWebPushRuntime()
    return webPushLaunchRouteFromUrl().takeIf(String::isNotBlank)
}

/** Notification clicks while a page is open; a cold start is reported by [webPushLaunchRoute]. */
public val FirebasePush.webPushClicks: Flow<WebPushClick>
    get() = webPushClickHub.asSharedFlow()

private val webPushClickHub = MutableSharedFlow<WebPushClick>(
    extraBufferCapacity = 16,
)

private val browserJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

/**
 * Browser/Wasm [PushPlugin] runtime.
 *
 * [register] asks for notification permission when [WebPushConfig.requestPermissionOnRegister] is
 * set, registers the service worker at [WebPushConfig.serviceWorkerUrl], subscribes through
 * `PushManager` with the VAPID key, and reports the endpoint as [PushRegistrationId]. Payloads are
 * displayed by the service worker even when the page is closed; while a page is open the same
 * envelope also arrives here, runs through [PushMessageProcessor], and is emitted on
 * [notifications] without being shown twice. A browser without the required APIs keeps the
 * contract installed, reports [PushPermissionStatus.UNAVAILABLE], and leaves `register()` a no-op
 * so a shared composition root still works.
 */
internal class WebPushRuntime(
    override val messageProcessor: PushMessageProcessor,
    private val config: WebPushConfig,
    /** `false` keeps the browser notification APIs but never subscribes to Web Push. */
    private val subscribesToWebPush: Boolean = true,
) : PushPlugin {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pollingJob: Job? = null

    init {
        installWebPushRuntime()
    }

    override val registrationId: StateFlow<PushRegistrationId?> = PushEventHub.registrationId

    override val notifications: Flow<PushNotification> = PushEventHub.notifications

    override suspend fun register() {
        if (!subscribesToWebPush) throw PushException(LOCAL_PUSH_REGISTER_MESSAGE)
        if (!webPushSupported()) {
            PushEventHub.onUnregistered()
            return
        }

        if (config.requestPermissionOnRegister && webPushPermission() == "default") {
            webPushRequestPermission()
            // `subscribe` runs before the user answers the prompt would fail with a permission
            // error, so wait for the decision; a prompt left open keeps the subscription pending and
            // is reported by the subscribe timeout below.
            withTimeoutOrNull(PERMISSION_TIMEOUT_MILLIS) {
                while (webPushPermission() == "default") delay(STATE_POLL_MILLIS)
            }
        }

        startEventPolling()
        webPushSubscribe(
            workerUrl = config.serviceWorkerUrl,
            scope = config.serviceWorkerScope,
            vapidKey = config.vapidPublicKey.orEmpty(),
        )

        val state = awaitSubscriptionState(SUBSCRIBE_TIMEOUT_MILLIS)
        if (state.status == "subscribed" && state.endpoint.isNotBlank()) {
            PushEventHub.onRegistered(state.endpoint)
            return
        }

        PushEventHub.onUnregistered()
        throw PushException(
            state.error.ifBlank { "Browser push subscription did not complete (state: ${state.status})." },
        )
    }

    override suspend fun unregister() {
        if (webPushSupported()) {
            webPushUnsubscribe()
            awaitStatus("idle", UNSUBSCRIBE_TIMEOUT_MILLIS)
        }
        PushEventHub.onUnregistered()
        pollingJob?.cancel()
        pollingJob = null
    }

    override suspend fun permissionStatus(): PushPermissionStatus =
        permissionStatusFromBrowser(webPushPermission())

    private fun startEventPolling() {
        if (pollingJob != null) return
        pollingJob = scope.launch {
            while (isActive) {
                drainEvents()
                delay(EVENT_POLL_MILLIS)
            }
        }
    }

    private suspend fun drainEvents() {
        val raw = webPushPopEvents()
        if (raw.isEmpty() || raw == "[]") return
        val events = runCatching { browserJson.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return
        events.forEach { element ->
            val event = element as? JsonObject ?: return@forEach
            when (event.string("kind")) {
                "push" -> {
                    val payload = event.string("payload") ?: return@forEach
                    val message = PushPayloadCodec.decode(payload) ?: return@forEach
                    PushEventHub.onMessageReceived(message)
                }

                "resubscribe" -> {
                    val endpoint = event.string("payload").orEmpty()
                    if (endpoint.isNotBlank()) {
                        PushEventHub.onRegistered(endpoint)
                    } else {
                        PushEventHub.onUnregistered()
                    }
                }

                "click" -> webPushClickHub.tryEmit(
                    WebPushClick(
                        route = event.string("route")?.takeIf(String::isNotBlank),
                        messageId = event.string("messageId")?.takeIf(String::isNotBlank),
                        data = parseDataField(event.string("data")),
                    ),
                )
            }
        }
    }

    private suspend fun awaitSubscriptionState(timeoutMillis: Long): BrowserSubscriptionState =
        withTimeoutOrNull(timeoutMillis) {
            var state = readBrowserState()
            while (state.status != "subscribed" && state.status != "failed") {
                delay(STATE_POLL_MILLIS)
                state = readBrowserState()
            }
            state
        } ?: readBrowserState()

    private suspend fun awaitStatus(target: String, timeoutMillis: Long) {
        withTimeoutOrNull(timeoutMillis) {
            while (readBrowserState().status != target) {
                delay(STATE_POLL_MILLIS)
            }
        }
    }

}

private const val EVENT_POLL_MILLIS = 250L
private const val STATE_POLL_MILLIS = 200L
private const val SUBSCRIBE_TIMEOUT_MILLIS = 20_000L
private const val UNSUBSCRIBE_TIMEOUT_MILLIS = 5_000L
private const val PERMISSION_TIMEOUT_MILLIS = 180_000L

private class BrowserSubscriptionState(
    val status: String,
    val endpoint: String,
    val p256dh: String,
    val auth: String,
    val error: String,
)

private fun readBrowserState(): BrowserSubscriptionState {
    val raw = webPushState()
    val root = runCatching { browserJson.parseToJsonElement(raw) as? JsonObject }.getOrNull()
    return BrowserSubscriptionState(
        status = root.string("status") ?: "idle",
        endpoint = root.string("endpoint").orEmpty(),
        p256dh = root.string("p256dh").orEmpty(),
        auth = root.string("auth").orEmpty(),
        error = root.string("error").orEmpty(),
    )
}

private fun parseDataField(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    val root = runCatching { browserJson.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return emptyMap()
    return buildMap {
        root.forEach { (key, value) -> value.textValue()?.let { put(key, it) } }
    }
}

private fun JsonObject?.string(key: String): String? =
    this?.get(key)?.let { element -> (element as? JsonPrimitive)?.content }

private fun JsonElement.textValue(): String? = (this as? JsonPrimitive)?.content
