package run.thespot.weft.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.StateFlow

/**
 * Drives one share request.
 *
 * A launcher is created by [rememberWeftShareSheet] and lives with the composition that made it.
 * [share] presents the platform sheet; the outcome arrives through the `onResult` callback and
 * through [state], exactly once per request.
 */
public interface WeftShareLauncher {
    /** What this build and platform can do; read it before showing a share button. */
    public val capability: WeftShareCapability

    /** The current request's state. */
    public val state: StateFlow<WeftShareState>

    /** Presents the system sheet, or copies to the clipboard when that is all the platform has. */
    public fun share(request: WeftShareRequest)
}

/**
 * Remembers a share launcher for the composition.
 *
 * ```kotlin
 * val sheet = rememberWeftShareSheet { result ->
 *     when (result) {
 *         is WeftShareResult.HandedOff, WeftShareResult.Completed -> Unit
 *         WeftShareResult.Cancelled -> Unit
 *         is WeftShareResult.CopiedToClipboard -> showSnack("Copied")
 *         is WeftShareResult.Unavailable -> showSnack("Sharing is not available here")
 *         is WeftShareResult.Failed -> report(result.failure)
 *     }
 * }
 * if (sheet.capability != WeftShareCapability.None) {
 *     Button(onClick = { sheet.share(WeftShareRequest(WeftShareContent.Link(url))) }) {
 *         Text(if (sheet.capability == WeftShareCapability.Sheet) "Share" else "Copy link")
 *     }
 * }
 * ```
 *
 * The launcher is a composition-scoped object rather than a view-model dependency because every
 * platform needs "present it right now, inside the click": Android registers an activity result for
 * the chooser, iOS presents from the current view controller, and the Web calls `navigator.share`
 * inside the user gesture the click provides.
 *
 * @param onResult receives every outcome exactly once.
 */
@Composable
public fun rememberWeftShareSheet(
    onResult: (WeftShareResult) -> Unit = {},
): WeftShareLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    val session = remember { WeftShareSession() }
    return rememberWeftPlatformShareSheet(session) { result -> latestOnResult(result) }
}

/** The platform share surface every target implements. */
@Composable
internal expect fun rememberWeftPlatformShareSheet(
    session: WeftShareSession,
    onResult: (WeftShareResult) -> Unit,
): WeftShareLauncher

/**
 * A launcher for a platform with no share sheet and no clipboard.
 *
 * Desktop and the Web keep the contract so a shared screen needs no platform branch; [share]
 * reports [WeftShareResult.Unavailable] with the supplied detail instead of doing nothing.
 */
internal class UnsupportedWeftShareLauncher(
    private val session: WeftShareSession,
    private val onResult: (WeftShareResult) -> Unit,
    override val capability: WeftShareCapability,
    private val detail: String,
) : WeftShareLauncher {
    override val state: StateFlow<WeftShareState> get() = session.state

    override fun share(request: WeftShareRequest) {
        session.fail(
            result = WeftShareResult.Unavailable(
                WeftShareFailure(reason = WeftShareFailureReason.Unsupported, message = detail),
            ),
            onResult = onResult,
        )
    }
}

/** The largest file set Android's chooser carries before `TransactionTooLargeException` territory. */
internal const val WEFT_SHARE_ANDROID_MAX_BYTES: Int = 1024 * 1024
