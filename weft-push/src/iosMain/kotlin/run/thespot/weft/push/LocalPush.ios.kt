package run.thespot.weft.push

import kotlinx.cinterop.ExperimentalForeignApi

internal actual fun createLocalPushPlugin(config: FirebasePushConfig): PushPlugin =
    IosLocalPushRuntime(config.messageProcessor)

/**
 * Local-notification runtime for iOS.
 *
 * Presentation and cancellation are the platform actuals [FirebasePush] also uses -
 * `UNUserNotificationCenter` owns them, not Firebase - so only the provider registration is missing.
 * The permission read and the authorization prompt are the same calls the provider adapter makes.
 */
private class IosLocalPushRuntime(
    messageProcessor: PushMessageProcessor,
) : LocalPushRuntime(messageProcessor) {
    override suspend fun permissionStatus(): PushPermissionStatus = iosNotificationPermissionStatus()
}

/**
 * Requests iOS notification authorization for [LocalPush].
 *
 * iOS shows the prompt once; a later denial is changed in Settings. Call this from app-owned
 * permission UI (a button press), then read [PushPlugin.permissionStatus] for the answer.
 */
@OptIn(ExperimentalForeignApi::class)
public suspend fun LocalPush.requestNotificationPermission(): PushPermissionStatus {
    requestIosNotificationAuthorization()
    return iosNotificationPermissionStatus()
}
