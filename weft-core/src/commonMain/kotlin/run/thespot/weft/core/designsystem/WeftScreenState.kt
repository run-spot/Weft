package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import run.thespot.weft.core.designsystem.icons.WeftIcons
import run.thespot.weft.core.game.WeftGameState

/**
 * Why a screen failed, at the level a screen's copy cares about.
 *
 * The kind is guidance, not a detector: a screen knows whether its request went offline or the
 * server answered with an error, so it says which, and the state view's copy and mark follow.
 * [Unknown] covers everything a screen cannot classify, including a platform that cannot run a
 * requested engine at all.
 */
public enum class WeftFailureKind {
    /** The device has no usable connection; the fix is to retry when it does. */
    Offline,

    /** The server answered and the answer was a failure; the fix may need a retry or a later time. */
    Server,

    /** The screen cannot classify the failure, or the failure is a configuration outcome. */
    Unknown,
}

/**
 * One action a state view offers: a label and what it runs.
 *
 * A state action is a value rather than a composable slot so a screen can describe its empty or
 * failed state as data — the state model, a snapshot test, and a preview all hold the same thing.
 *
 * @param label the button's text, written as the action ("Add a place", "Try again").
 * @param onClick what the action runs.
 */
public class WeftStateAction(
    public val label: String,
    public val onClick: () -> Unit,
) {
    init {
        require(label.isNotBlank()) { "A state action needs a label." }
    }
}

/**
 * The state a screen is in, from nothing asked to content shown or a failure explained.
 *
 * A screen already has two state models in Weft — [WeftGameState] for an engine's lifetime and
 * `WeftWebLoadingState` for a page load — and both map into this one, because an overlay, a skeleton,
 * and an error view have to bind to one source of truth regardless of what produced the wait. This
 * model does not replace either: the mappings are [WeftGameState.toScreenState] and the web-view
 * leaf's own.
 *
 * ```kotlin
 * var state: WeftScreenState by remember { mutableStateOf(WeftScreenState.Loading()) }
 *
 * WeftScreenStateHost(
 *     state = state,
 *     skeleton = { TripListSkeleton() },
 *     content = { TripList(trips) },
 * )
 * ```
 */
public sealed interface WeftScreenState {
    /** Nothing has been requested yet; a screen draws its content area without a wait. */
    public data object Idle : WeftScreenState

    /**
     * Something the screen needs is on its way.
     *
     * @param progress completion in `0f..1f`, or `null` when the source reports no measurable
     *   progress. `null` is the indeterminate case, not zero.
     * @param message what is happening, in the reader's words, or `null` for no label.
     */
    public data class Loading(
        public val progress: Float? = null,
        public val message: String? = null,
    ) : WeftScreenState {
        init {
            require(progress == null || progress.isFinite() && progress in 0f..1f) {
                "Loading progress must be null or between 0f and 1f, but was $progress."
            }
        }
    }

    /** The content is drawn. */
    public data object Ready : WeftScreenState

    /**
     * There is nothing to show, and that is a normal outcome.
     *
     * @param title the state's headline, saying why it is empty.
     * @param body one or two sentences on what to do next, or `null`.
     * @param icon the mark above the title, or `null` for none. A [WeftIcons] value is the usual
     *   choice.
     * @param action the primary action, normally the way to create the first item, or `null` when
     *   the state has nothing to offer.
     */
    public data class Empty(
        public val title: String,
        public val body: String? = null,
        public val icon: ImageVector? = null,
        public val action: WeftStateAction? = null,
    ) : WeftScreenState

    /**
     * The content could not be shown.
     *
     * @param kind why the screen failed, at the level its copy follows.
     * @param message the failure in the reader's words; it is the headline the state view draws.
     * @param detail optional diagnostic text for a developer build, or `null`.
     * @param retry the retry action, or `null` when retrying cannot help.
     */
    public data class Failed(
        public val kind: WeftFailureKind,
        public val message: String,
        public val detail: String? = null,
        public val retry: WeftStateAction? = null,
    ) : WeftScreenState {
        init {
            require(message.isNotBlank()) { "A failed state needs a message." }
        }
    }
}

/**
 * The timing rules a screen follows when it shows a loading state, in milliseconds.
 *
 * The numbers are part of the contract rather than each screen's taste, because they answer a
 * question every screen gets wrong on its own: a load that finishes in 120 ms must not flash a
 * spinner, and a progress bar that reaches 100% and vanishes in the same frame reads as a bug.
 */
public object WeftStateTiming {
    /**
     * How long a wait must last before a screen draws anything for it.
     *
     * A load shorter than this draws nothing: the flash of a spinner that appears and leaves inside
     * two frames is more distracting than the wait it described.
     */
    public const val ShowDelayMillis: Long = 300

    /**
     * How long a determinate overlay stays visible once it has shown.
     *
     * A progress bar that reaches 100% and disappears immediately reads as a glitch, so the overlay
     * keeps its last state for at least this long before it hands off to content.
     */
    public const val MinimumOverlayMillis: Long = 400

    /**
     * The alpha a loading overlay dims the content behind it with.
     *
     * The colour set has no scrim role, and a scrim token would change the [WeftColors] constructor
     * that every leaf recompiles against, so the dim stays a constant of this contract: a translucent
     * background reads the same on every leaf and follows light and dark mode with the page.
     */
    public const val OverlayScrimAlpha: Float = 0.32f
}

/**
 * Returns whether a wait has lasted long enough to draw, following [WeftStateTiming].
 *
 * A wait shorter than [WeftStateTiming.ShowDelayMillis] never shows anything; a wait that did show
 * keeps showing for [WeftStateTiming.MinimumOverlayMillis] after it ends, so content does not appear
 * in the same frame the progress bar does.
 *
 * @param isWaiting whether the screen is waiting right now.
 */
@Composable
public fun rememberWeftLoadingVisible(isWaiting: Boolean): Boolean {
    var visible by remember { mutableStateOf(false) }
    val shownAt = remember { mutableStateOf<TimeMark?>(null) }
    LaunchedEffect(isWaiting) {
        if (isWaiting) {
            delay(WeftStateTiming.ShowDelayMillis)
            visible = true
            shownAt.value = TimeSource.Monotonic.markNow()
        } else {
            val shown = shownAt.value
            if (visible && shown != null) {
                val shownFor = shown.elapsedNow().inWholeMilliseconds
                val remaining = WeftStateTiming.MinimumOverlayMillis - shownFor
                if (remaining > 0) delay(remaining)
            }
            visible = false
            shownAt.value = null
        }
    }
    return visible
}

/**
 * Draws a screen from one [WeftScreenState], so a screen does not re-implement the branches.
 *
 * The host owns the decisions a screen otherwise gets wrong one at a time:
 *
 * - A wait shorter than [WeftStateTiming.ShowDelayMillis] draws nothing, and one that did show stays
 *   for [WeftStateTiming.MinimumOverlayMillis] (`rememberWeftLoadingVisible`).
 * - A cold entry — nothing drawn yet — shows [skeleton], which keeps the loaded layout's geometry.
 *   A refresh over content that is already drawn shows the loading overlay instead, so the reader
 *   keeps what they were reading.
 * - An [WeftScreenState.Empty] state is drawn instead of content, with its icon and action.
 * - A [WeftScreenState.Failed] state that arrives after content was drawn does not erase it: when
 *   [onContentFailure] is provided the host keeps the content and reports the failure, which a screen
 *   shows as a snackbar or banner. Without it the failure replaces the content.
 *
 * The host is a polite live region, so a state change is announced to a screen reader without
 * stealing focus.
 *
 * @param state the screen's current state.
 * @param skeleton what a cold entry draws while it waits, or `null` for the design system's loading
 *   overlay.
 * @param onContentFailure what to do with a failure that arrived after content was drawn, or `null`
 *   to draw the failure instead of the content.
 * @param content the screen's content, drawn whenever there is something to show.
 */
@Composable
public fun WeftScreenStateHost(
    state: WeftScreenState,
    modifier: Modifier = Modifier,
    skeleton: (@Composable () -> Unit)? = null,
    onContentFailure: ((WeftScreenState.Failed) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var hasDrawnContent by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state is WeftScreenState.Ready || state is WeftScreenState.Empty) {
            hasDrawnContent = true
        }
        if (state is WeftScreenState.Failed && hasDrawnContent && onContentFailure != null) {
            onContentFailure(state)
        }
    }
    val waiting = state is WeftScreenState.Loading
    val visible = rememberWeftLoadingVisible(waiting)
    val failureAfterContent =
        state is WeftScreenState.Failed && hasDrawnContent && onContentFailure != null

    Box(modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        when {
            state is WeftScreenState.Loading && hasDrawnContent -> {
                WeftLoadingOverlay(
                    visible = visible,
                    progress = state.progress,
                    message = state.message,
                ) {
                    content()
                }
            }

            state is WeftScreenState.Loading -> {
                if (visible) {
                    val placeholder = skeleton
                    if (placeholder != null) {
                        placeholder()
                    } else {
                        designSystem().loadingOverlay(
                            progress = state.progress,
                            message = state.message,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            state is WeftScreenState.Empty -> {
                val action = state.action
                WeftStateView(
                    title = state.title,
                    body = state.body,
                    icon = state.icon,
                    actionLabel = action?.label,
                    onAction = { action?.onClick?.invoke() },
                )
            }

            state is WeftScreenState.Failed && !failureAfterContent -> {
                val retry = state.retry
                WeftStateView(
                    title = state.message,
                    body = state.detail,
                    icon = when (state.kind) {
                        WeftFailureKind.Offline -> WeftIcons.Warning
                        WeftFailureKind.Server, WeftFailureKind.Unknown -> WeftIcons.Error
                    },
                    actionLabel = retry?.label,
                    onAction = { retry?.onClick?.invoke() },
                )
            }

            else -> content()
        }
    }
}

/** Maps an engine's lifecycle onto the screen state a host draws. */
public fun WeftGameState.toScreenState(): WeftScreenState = when (this) {
    WeftGameState.Initializing -> WeftScreenState.Loading()
    is WeftGameState.Loading -> WeftScreenState.Loading(progress)
    WeftGameState.Running -> WeftScreenState.Ready
    // A paused game still has its scene on screen; pausing is not a wait and not a failure.
    WeftGameState.Paused -> WeftScreenState.Ready
    is WeftGameState.Error -> WeftScreenState.Failed(WeftFailureKind.Unknown, message)
    // The engine has no runtime for this target: a configuration outcome the reader can act on,
    // with no retry, rather than an error they did not cause.
    is WeftGameState.Unsupported -> WeftScreenState.Failed(WeftFailureKind.Unknown, reason)
}
