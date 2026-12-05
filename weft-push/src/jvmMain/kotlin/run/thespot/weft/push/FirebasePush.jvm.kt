package run.thespot.weft.push

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import run.thespot.weft.core.Weft

internal actual fun createFirebasePushPlugin(config: FirebasePushConfig): PushPlugin =
    DesktopPushRuntime(
        messageProcessor = config.messageProcessor,
        config = config.desktop,
        dispatcher = desktopNotificationDispatcher(applicationName = config.desktop.applicationName),
    )

@Suppress("UNUSED_PARAMETER")
internal actual fun installFirebasePush(plugin: PushPlugin, scope: Weft): Unit = Unit

/**
 * Fail-safe platform hooks.
 *
 * [DesktopPushRuntime] overrides the presenting members with its configured dispatcher, so these
 * top-level hooks only serve a third-party [PushPlugin] implementation that keeps the interface
 * defaults. They do nothing rather than guess an OS command without the runtime's configuration.
 */
@Suppress("UNUSED_PARAMETER")
internal actual suspend fun showPlatformPushNotification(notification: PushNotificationRequest): Unit = Unit

@Suppress("UNUSED_PARAMETER")
internal actual suspend fun cancelPlatformPushNotification(id: String): Unit = Unit

internal actual suspend fun cancelAllPlatformPushNotifications(): Unit = Unit

/**
 * Desktop JVM [PushPlugin] runtime.
 *
 * Two paths share this runtime. Local notifications are presented through the operating system's
 * own presenter (see [desktopNotificationDispatcher]); a host without one, such as a headless CI
 * machine, reports [PushPermissionStatus.UNAVAILABLE] and drops presentation instead of failing
 * the caller. When [DesktopPushConfig.streamUrl] is configured, [register] opens that stream in the
 * background, and every payload runs through [PushMessageProcessor]: the normalized message is
 * emitted on [notifications] and a `Display` decision is also presented as an OS notification. With
 * no stream URL the runtime is local-notification only and no provider registration ID exists, so
 * [registrationId] stays `null` on this platform.
 */
internal class DesktopPushRuntime(
    override val messageProcessor: PushMessageProcessor,
    private val config: DesktopPushConfig,
    private val dispatcher: DesktopNotificationDispatcher = desktopNotificationDispatcher(),
    private val bridgeFactory: DesktopPushBridgeFactory = HttpDesktopPushBridgeFactory,
) : PushPlugin {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var bridge: DesktopPushBridge? = null

    override val registrationId: StateFlow<PushRegistrationId?> = PushEventHub.registrationId

    override val notifications: Flow<PushNotification> = PushEventHub.notifications

    override suspend fun register() {
        if (config.streamUrl.isNullOrBlank() || bridge != null) return
        bridge = bridgeFactory.create(config) { payload -> handleStreamPayload(payload) }.also { it.start(scope) }
    }

    override suspend fun unregister() {
        bridge?.stop()
        bridge = null
        PushEventHub.onUnregistered()
    }

    override suspend fun permissionStatus(): PushPermissionStatus = dispatcher.availability()

    override suspend fun showNotification(notification: PushNotificationRequest) {
        dispatcher.show(notification)
    }

    override suspend fun cancelNotification(id: String) {
        dispatcher.cancel(id)
    }

    override suspend fun cancelAllNotifications() {
        dispatcher.cancelAll()
    }

    /**
     * Runs one stream envelope through the shared policy and presents a `Display` result.
     *
     * A payload that is not a notification envelope is ignored, which keeps keep-alive text and
     * server diagnostics out of the notification stream.
     */
    internal suspend fun handleStreamPayload(payload: String) {
        val message = PushPayloadCodec.decode(payload) ?: return
        val decision = PushEventHub.onMessageReceived(message)
        if (decision is PushMessageDecision.Display && config.presentStreamNotifications) {
            dispatcher.show(decision.notification)
        }
    }

    /** Stops the background stream when the runtime is discarded by its owner. */
    internal fun close() {
        bridge?.stop()
        bridge = null
        scope.cancel()
    }
}
