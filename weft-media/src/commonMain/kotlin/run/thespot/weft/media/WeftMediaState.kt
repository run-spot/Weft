package run.thespot.weft.media

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What one launcher is doing.
 *
 * A screen observes this flow to disable a button while a pick is open, show a progress indicator
 * while images are resized, and report the outcome. [Completed] carries the same images the result
 * callback received, so a screen that recomposes can still render them.
 */
public sealed interface WeftMediaState {
    /** No pick or capture has run yet. */
    public data object Idle : WeftMediaState

    /** The platform sheet is open. */
    public data object Launching : WeftMediaState

    /** The platform returned [selectedCount] images and they are being resized and encoded. */
    public data class Processing(public val selectedCount: Int) : WeftMediaState {
        init {
            require(selectedCount > 0) {
                "selectedCount must be positive, was $selectedCount"
            }
        }
    }

    /** The request finished with at least one image. */
    public data class Completed(public val images: List<WeftPickedImage>) : WeftMediaState {
        init {
            require(images.isNotEmpty()) { "a completed state needs at least one image" }
        }
    }

    /** The user dismissed the sheet. */
    public data object Cancelled : WeftMediaState

    /** The request could not produce an image. */
    public data class Failed(public val failure: WeftMediaFailure) : WeftMediaState
}

/**
 * The state machine every platform launcher reports through.
 *
 * Keeping the transitions here means Android, iOS, and the unsupported platforms cannot disagree
 * about which state follows a pick, a dismissal, or a failure, and a test can drive the machine
 * without a device.
 *
 * @param source where this session takes its input from.
 * @param transform how the session's images are resized and encoded.
 */
internal class WeftMediaSession(
    val source: WeftMediaSource,
    val transform: WeftImageTransform,
) {
    private val mutableState: MutableStateFlow<WeftMediaState> =
        MutableStateFlow(WeftMediaState.Idle)

    /** The current state. */
    val state: StateFlow<WeftMediaState> = mutableState

    /** Records that the platform sheet is opening. */
    fun markLaunching() {
        mutableState.value = WeftMediaState.Launching
    }

    /** Records that [selectedCount] images came back and are being processed. */
    fun markProcessing(selectedCount: Int) {
        require(selectedCount > 0) {
            "selectedCount must be positive, was $selectedCount"
        }
        mutableState.value = WeftMediaState.Processing(selectedCount)
    }

    /** Records the outcome and leaves the machine in its matching state. */
    fun finish(result: WeftMediaResult) {
        mutableState.value = when (result) {
            is WeftMediaResult.Success -> WeftMediaState.Completed(result.images)
            WeftMediaResult.Cancelled -> WeftMediaState.Cancelled
            is WeftMediaResult.Failed -> WeftMediaState.Failed(result.failure)
        }
    }

    /** Finishes with a failure built from [reason] and [message]. */
    fun fail(reason: WeftMediaFailureReason, message: String) {
        finish(
            WeftMediaResult.Failed(
                WeftMediaFailure(reason = reason, message = message),
            ),
        )
    }
}
