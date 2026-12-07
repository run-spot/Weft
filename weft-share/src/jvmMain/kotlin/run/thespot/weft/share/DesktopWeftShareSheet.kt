package run.thespot.weft.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

/** The dispatcher a handler uses on Desktop when the app does not supply a scope. */
internal actual fun weftDeepLinkDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Main

/**
 * The Desktop share surface.
 *
 * A Desktop window has no system share sheet: the platforms that have one are the mobile ones, and
 * macOS's `NSSharingServicePicker` would need a JNI or Swift bridge this module does not add. So
 * Desktop does not pretend. Text and links go to the system clipboard and the result says
 * [WeftShareResult.CopiedToClipboard]; files report [WeftShareResult.Unavailable] with
 * [WeftShareFailureReason.Unsupported], because the AWT clipboard cannot carry a file grant a target
 * could read.
 */
@Composable
internal actual fun rememberWeftPlatformShareSheet(
    session: WeftShareSession,
    onResult: (WeftShareResult) -> Unit,
): WeftShareLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    return remember(session) {
        DesktopWeftShareLauncher(session = session) { result -> latestOnResult(result) }
    }
}

/** Copies what a Desktop clipboard can carry and reports what it cannot. */
internal class DesktopWeftShareLauncher(
    private val session: WeftShareSession,
    private val onResult: (WeftShareResult) -> Unit,
) : WeftShareLauncher {
    override val capability: WeftShareCapability = WeftShareCapability.ClipboardOnly

    override val state: StateFlow<WeftShareState> get() = session.state

    override fun share(request: WeftShareRequest) {
        val token = session.begin()
        request.emptyContentFailure()?.let {
            session.finish(token, WeftShareResult.Failed(it), onResult)
            return
        }
        val result = when (val content = request.content) {
            is WeftShareContent.Text -> copyToClipboard(
                text = content.text,
                field = WeftShareClipboardField.Text,
            )
            is WeftShareContent.Link -> copyToClipboard(
                text = content.text?.let { "${it}\n${content.url}" } ?: content.url,
                field = WeftShareClipboardField.Link,
            )
            is WeftShareContent.File -> filesUnavailable()
            is WeftShareContent.Files -> filesUnavailable()
        }
        session.finish(token, result, onResult)
    }

    private fun copyToClipboard(text: String, field: WeftShareClipboardField): WeftShareResult {
        if (text.isBlank()) {
            return WeftShareResult.Failed(
                WeftShareFailure(
                    reason = WeftShareFailureReason.EmptyContent,
                    message = "the request has no text to copy",
                ),
            )
        }
        return try {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
            WeftShareResult.CopiedToClipboard(setOf(field))
        } catch (exception: Exception) {
            WeftShareResult.Failed(
                WeftShareFailure(
                    reason = WeftShareFailureReason.Platform,
                    message = exception.message ?: "the system clipboard is not available",
                    cause = exception,
                ),
            )
        }
    }

    private fun filesUnavailable(): WeftShareResult = WeftShareResult.Unavailable(
        WeftShareFailure(
            reason = WeftShareFailureReason.Unsupported,
            message = "Desktop has no system share sheet and the clipboard cannot carry a file " +
                "grant; upload the file from the app instead.",
        ),
    )
}
