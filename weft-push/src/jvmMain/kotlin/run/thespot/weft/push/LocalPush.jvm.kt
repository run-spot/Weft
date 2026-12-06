package run.thespot.weft.push

internal actual fun createLocalPushPlugin(config: FirebasePushConfig): PushPlugin =
    DesktopPushRuntime(
        messageProcessor = config.messageProcessor,
        config = config.desktop,
        dispatcher = desktopNotificationDispatcher(applicationName = config.desktop.applicationName),
    )
