package run.thespot.weft.push

/** How the Desktop remote-push bridge opens its stream. */
public enum class PushStreamProtocol {
    /** A `ws://` or `wss://` URL uses WebSocket; every other URL uses Server-Sent Events. */
    AUTO,

    /** Read `text/event-stream` lines with `java.net.http.HttpClient`. */
    SERVER_SENT_EVENTS,

    /** Upgrade the URL to a WebSocket and read one notification envelope per text frame. */
    WEBSOCKET,
}

/**
 * Desktop (JVM) push options: the operating-system notification presenter and an optional remote
 * push bridge.
 *
 * The Desktop runtime always presents local notifications through the host OS (macOS
 * `osascript`, Windows PowerShell toast, Linux `notify-send`) and reports
 * [PushPermissionStatus.UNAVAILABLE] instead of failing when no presenter is reachable, such as a
 * headless CI machine.
 *
 * Set [streamUrl] to receive remote notifications without Firebase: [PushPlugin.register] opens
 * the stream in the background, runs [FirebasePushConfig.messageProcessor] on every payload, emits
 * the normalized message on [PushPlugin.notifications], and presents `Display` results as OS
 * notifications. Without a stream URL the Desktop runtime is local-notification only, and no
 * provider registration ID exists (`registrationId` stays `null`).
 *
 * The wire format is one JSON object per Server-Sent Events `data` field or WebSocket text frame:
 * `{"title": "...", "body": "...", "type": "...", "route": "...", "sentAt": "...",
 * "data": {"key": "value"}}`. The reserved FCM keys (`weft.title`, `weft.body`, `weft.type`,
 * `weft.route`, `weft.messageId`, `weft.sentAt`, `weft.data.*`) are accepted too, so one backend can
 * address every platform. The sending server owns this stream; `weft-push` never opens a socket
 * unless a stream URL is configured.
 */
public class DesktopPushConfig(
    /** Remote push stream URL; `null` keeps Desktop local-notification only. */
    public var streamUrl: String? = null,
    /** Stream transport to use. [PushStreamProtocol.AUTO] derives it from the URL scheme. */
    public var streamProtocol: PushStreamProtocol = PushStreamProtocol.AUTO,
    /** Extra request headers, for example an `Authorization` value issued to this desktop client. */
    public var headers: Map<String, String> = emptyMap(),
    /** First reconnect delay after the stream closes; later attempts back off from here. */
    public var reconnectDelayMillis: Long = 5_000L,
    /** Upper bound for the exponential reconnect backoff. */
    public var maxReconnectDelayMillis: Long = 60_000L,
    /** Also present stream payloads as OS notifications when the processor returns `Display`. */
    public var presentStreamNotifications: Boolean = true,
    /** Application name shown by the OS notification presenter. */
    public var applicationName: String = "Weft",
)

/**
 * Web (`wasmJs`) push options: the browser Notification API plus a Web Push subscription.
 *
 * The browser runtime keeps the shared [PushPlugin] contract and adds browser-specific behavior:
 * [PushPlugin.register] asks for notification permission when
 * [requestPermissionOnRegister] is set, registers the service worker at [serviceWorkerUrl],
 * subscribes through `PushManager` with [vapidPublicKey], and reports the subscription endpoint as
 * [PushRegistrationId]. Delivery happens in the service worker the app serves at
 * [serviceWorkerUrl] (see `weft-push/src/wasmJsMain/resources/weft-push-sw.js`), which runs while
 * the page is closed; messages arrive in the page as [PushPlugin.notifications] when a client is
 * open, and a notification click arrives through `FirebasePush.webPushClicks`.
 *
 * Web Push requires a secure context (`https` or `localhost`) and a browser that exposes
 * `Notification`, `ServiceWorker`, and `PushManager`. A browser without them reports
 * [PushPermissionStatus.UNAVAILABLE] and keeps `register()` a no-op.
 */
public class WebPushConfig(
    /**
     * VAPID public key of the application server, Base64 URL-safe without padding, as issued by
     * `web-push generate-vapid-keys` or an equivalent push service. Required by Chrome and other
     * browsers that enforce `userVisibleOnly`; `null` attempts a subscription without it and
     * reports the browser error instead of pretending registration succeeded.
     */
    public var vapidPublicKey: String? = null,
    /** Path where the consuming app serves the push service worker. */
    public var serviceWorkerUrl: String = DEFAULT_SERVICE_WORKER_URL,
    /** Registration scope of the service worker; it must cover the page that registers it. */
    public var serviceWorkerScope: String = "/",
    /** Ask for notification permission from `register()` when the browser has not decided yet. */
    public var requestPermissionOnRegister: Boolean = true,
) {
    public companion object {
        /** Default worker path; the app must serve the worker script at this path. */
        public const val DEFAULT_SERVICE_WORKER_URL: String = "/weft-push-sw.js"
    }
}
