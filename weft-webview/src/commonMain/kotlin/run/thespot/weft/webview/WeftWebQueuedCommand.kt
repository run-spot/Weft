package run.thespot.weft.webview

/** A navigator request waiting for, or being handed to, the platform view. */
internal sealed interface WeftWebQueuedCommand {
    data class LoadUrl(val url: String, val headers: Map<String, String>) : WeftWebQueuedCommand

    data class LoadHtml(
        val data: String,
        val baseUrl: String?,
        val mimeType: String,
        val encoding: String,
    ) : WeftWebQueuedCommand

    data class PostUrl(val url: String, val postData: ByteArray?) : WeftWebQueuedCommand

    data object Reload : WeftWebQueuedCommand

    data object StopLoading : WeftWebQueuedCommand

    data object GoBack : WeftWebQueuedCommand

    data object GoForward : WeftWebQueuedCommand

    data class Evaluate(
        val script: String,
        val callback: ((String?, Throwable?) -> Unit)?,
    ) : WeftWebQueuedCommand
}
