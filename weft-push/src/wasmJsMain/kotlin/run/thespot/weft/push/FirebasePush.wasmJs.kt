package run.thespot.weft.push

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import run.thespot.weft.core.Weft

internal actual fun createFirebasePushPlugin(processor: PushMessageProcessor): PushPlugin =
    WebPushRuntime(processor)

@Suppress("UNUSED_PARAMETER")
internal actual fun installFirebasePush(plugin: PushPlugin, scope: Weft): Unit = Unit

@Suppress("UNUSED_PARAMETER")
internal actual suspend fun showPlatformPushNotification(notification: PushNotificationRequest): Unit = Unit

@Suppress("UNUSED_PARAMETER")
internal actual suspend fun cancelPlatformPushNotification(id: String): Unit = Unit

internal actual suspend fun cancelAllPlatformPushNotifications(): Unit = Unit

/**
 * Browser/Wasm [PushPlugin] runtime for builds that include `weft-push` in a shared composition
 * root.
 *
 * Browser push requires a service worker, an application-server push subscription, and the
 * Notifications API, which are outside this slice. A Web build therefore keeps the shared contract
 * installed, reports [PushPermissionStatus.UNAVAILABLE], and completes [register] and [unregister]
 * without throwing.
 */
private class WebPushRuntime(
    override val messageProcessor: PushMessageProcessor,
) : PushPlugin {
    override val registrationId: StateFlow<PushRegistrationId?> = PushEventHub.registrationId

    override val notifications: Flow<PushNotification> = PushEventHub.notifications

    override suspend fun register(): Unit = Unit

    override suspend fun unregister(): Unit {
        PushEventHub.onUnregistered()
    }

    override suspend fun permissionStatus(): PushPermissionStatus = PushPermissionStatus.UNAVAILABLE
}
