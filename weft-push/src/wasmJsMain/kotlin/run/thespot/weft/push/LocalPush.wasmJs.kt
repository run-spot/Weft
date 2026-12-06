package run.thespot.weft.push

internal actual fun createLocalPushPlugin(config: FirebasePushConfig): PushPlugin =
    WebPushRuntime(config.messageProcessor, config.web, subscribesToWebPush = false)
