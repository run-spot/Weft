package run.thespot.weft.push

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import run.thespot.weft.core.Weft

internal actual fun createFirebasePushPlugin(processor: PushMessageProcessor): PushPlugin =
    DesktopPushRuntime(processor)

@Suppress("UNUSED_PARAMETER")
internal actual fun installFirebasePush(plugin: PushPlugin, scope: Weft): Unit = Unit

@Suppress("UNUSED_PARAMETER")
internal actual suspend fun showPlatformPushNotification(notification: PushNotificationRequest): Unit = Unit

@Suppress("UNUSED_PARAMETER")
internal actual suspend fun cancelPlatformPushNotification(id: String): Unit = Unit

internal actual suspend fun cancelAllPlatformPushNotifications(): Unit = Unit

/**
 * Desktop JVM [PushPlugin] runtime for builds that include `weft-push` in a shared composition root.
 *
 * Firebase Cloud Messaging has no Desktop JVM SDK, so this implementation keeps the contract
 * installed so shared code compiles and reports [PushPermissionStatus.UNAVAILABLE] instead of
 * pretending to receive push messages. A desktop application that needs notifications supplies its
 * own platform integration outside this module.
 */
private class DesktopPushRuntime(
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
