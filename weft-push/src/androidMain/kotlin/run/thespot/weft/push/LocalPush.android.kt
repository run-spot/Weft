package run.thespot.weft.push

internal actual fun createLocalPushPlugin(config: FirebasePushConfig): PushPlugin =
    AndroidLocalPushRuntime(config.messageProcessor)

/**
 * Local-notification runtime for Android.
 *
 * Presentation, cancellation, and the permission read are the platform actuals [FirebasePush] also
 * uses; they only need the application context from [WeftPushAndroid] (or the default `FirebaseApp`
 * when the app configured one).
 */
private class AndroidLocalPushRuntime(
    messageProcessor: PushMessageProcessor,
) : LocalPushRuntime(messageProcessor) {
    override suspend fun permissionStatus(): PushPermissionStatus =
        AndroidPushNotificationService.permissionStatus(androidPushContext())
}
