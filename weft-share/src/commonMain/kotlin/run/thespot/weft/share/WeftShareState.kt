package run.thespot.weft.share

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What one launcher is doing.
 *
 * The same shape `weft-media` uses: a screen disables its share button while [Presenting] and
 * renders the outcome from [Finished], so a recomposition does not lose what happened.
 */
public sealed interface WeftShareState {
    /** No share has run yet. */
    public data object Idle : WeftShareState

    /** The platform sheet is open, or the content is being copied to the clipboard. */
    public data object Presenting : WeftShareState

    /** The request is over; [result] says how. */
    public data class Finished(public val result: WeftShareResult) : WeftShareState
}

/**
 * What this build and platform can do, so a screen can decide whether to show a share button.
 *
 * [ClipboardOnly] is not a degraded [Sheet]: Desktop has no system sheet at all and a browser
 * without `navigator.share` has none either, so a screen that offers [ClipboardOnly] must word its
 * button as "copy" rather than "share".
 */
public enum class WeftShareCapability {
    /** A system share sheet exists. */
    Sheet,

    /** No sheet exists, but text and links can reach the clipboard. */
    ClipboardOnly,

    /** Neither exists. */
    None,
}

/**
 * The state machine every platform share adapter reports through.
 *
 * Keeping the transitions here means Android, iOS, Desktop, and the Web cannot disagree about which
 * state follows a share, and that exactly one result per request reaches the callback even though a
 * chooser callback, an activity result, and a presented controller can all answer for one request.
 */
internal class WeftShareSession {
    private val mutableState: MutableStateFlow<WeftShareState> =
        MutableStateFlow(WeftShareState.Idle)

    /** The current state. */
    val state: StateFlow<WeftShareState> = mutableState

    private var started: Int = 0
    private var delivered: Int = -1

    /**
     * Starts a request and returns its token.
     *
     * The token identifies which request an asynchronous platform callback belongs to: a sheet that
     * closes after a newer request started must not report the newer request's result.
     */
    fun begin(): Int {
        started += 1
        mutableState.value = WeftShareState.Presenting
        return started
    }

    /** Records [result] for [token] and hands it to [onResult] once. */
    fun finish(token: Int, result: WeftShareResult, onResult: (WeftShareResult) -> Unit) {
        if (token != started || token == delivered) return
        delivered = token
        mutableState.value = WeftShareState.Finished(result)
        onResult(result)
    }

    /** Finishes a request that never reached the platform, for example a blank text. */
    fun fail(result: WeftShareResult, onResult: (WeftShareResult) -> Unit) {
        val token = begin()
        finish(token, result, onResult)
    }
}
