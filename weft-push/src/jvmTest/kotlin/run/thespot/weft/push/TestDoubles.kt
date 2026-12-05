package run.thespot.weft.push

import kotlinx.coroutines.CoroutineScope

internal class RecordingDesktopCommandRunner(
    private val handler: (List<String>) -> DesktopCommandResult = { DesktopCommandResult(0, "") },
) : DesktopCommandRunner {
    val commands: MutableList<List<String>> = mutableListOf()

    override suspend fun run(command: List<String>): DesktopCommandResult {
        commands += command
        return handler(command)
    }

    fun commandsStartingWith(executable: String): List<List<String>> =
        commands.filter { it.firstOrNull() == executable }
}

internal class RecordingDesktopNotificationDispatcher(
    var status: PushPermissionStatus = PushPermissionStatus.GRANTED,
) : DesktopNotificationDispatcher {
    val shown: MutableList<PushNotificationRequest> = mutableListOf()
    val cancelled: MutableList<String> = mutableListOf()
    var cancelAllCount: Int = 0

    override suspend fun availability(): PushPermissionStatus = status

    override suspend fun show(request: PushNotificationRequest) {
        shown += request
    }

    override suspend fun cancel(id: String) {
        cancelled += id
    }

    override suspend fun cancelAll() {
        cancelAllCount += 1
    }
}

internal class RecordingDesktopPushBridgeFactory : DesktopPushBridgeFactory {
    var config: DesktopPushConfig? = null
    var started: Int = 0
    var stopped: Int = 0
    private var handler: (suspend (String) -> Unit)? = null

    override fun create(config: DesktopPushConfig, onPayload: suspend (String) -> Unit): DesktopPushBridge {
        this.config = config
        this.handler = onPayload
        return object : DesktopPushBridge {
            override fun start(scope: CoroutineScope) {
                started += 1
            }

            override fun stop() {
                stopped += 1
            }
        }
    }

    suspend fun emit(payload: String) {
        requireNotNull(handler) { "The runtime has not created a bridge yet." }.invoke(payload)
    }
}
