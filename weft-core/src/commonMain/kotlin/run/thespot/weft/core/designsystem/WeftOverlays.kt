package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/**
 * Draws a modal bottom sheet from the bottom edge of the screen.
 *
 * The sheet is a modal surface: the content behind it is dimmed, a tap outside dismisses it, and
 * Android back and the iOS swipe/back affordance call [onDismissRequest]. The content is laid out in
 * a column above the bottom safe area, so a screen that opens a sheet from inside `WeftScaffold`
 * keeps its controls clear of the gesture bar.
 *
 * **On iOS 26 and newer with the Montage design system** the sheet is the system's page sheet: its
 * material and dismissal animation are UIKit's, it spans the window width, and it sizes itself to
 * the content it is given. What differs from the sheet described above:
 *
 * - **A tap outside does not dismiss it.** A page sheet has no public tap-outside dismissal, so only
 *   the grabber and a downward swipe dismiss, and both call [onDismissRequest]. A screen that must
 *   keep tap-outside has no native equivalent and stays on the Compose sheet.
 * - **The keyboard moves a field through Compose only.** The system's sheet reports the keyboard's
 *   overlap; the sheet does not move its content itself, so a field does not shift twice.
 *
 * [visible] and [onDismissRequest] stay the whole contract on that path: a swipe arrives at
 * [onDismissRequest] the way a scrim tap does, and setting `visible = false` still dismisses the
 * sheet. The native path is a build-level choice in the Montage leaf, not a per-screen switch;
 * rolling it back is a one-line change to that leaf and leaves app code untouched.
 *
 * ```kotlin
 * var filtersOpen by remember { mutableStateOf(false) }
 * WeftBottomSheet(visible = filtersOpen, onDismissRequest = { filtersOpen = false }) {
 *     WeftText("Filters", role = WeftTextRole.Title)
 *     FilterList(...)
 * }
 * ```
 *
 * @param visible whether the sheet is shown; changing it to `false` dismisses it on every platform.
 * @param onDismissRequest called when the user dismisses the sheet: a scrim tap, Android back, or
 *   the system sheet's grabber or downward swipe.
 * @param content sheet content, laid out in a column.
 */
@Composable
public fun WeftBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    designSystem().bottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        content = content,
    )
}

/**
 * Draws a modal dialog for a confirmation or a short decision.
 *
 * ```kotlin
 * WeftDialog(
 *     visible = confirmDelete,
 *     onDismissRequest = { confirmDelete = false },
 *     title = "Delete this drive?",
 *     text = "The recording cannot be restored.",
 *     confirmButton = {
 *         WeftButton("Delete", variant = WeftButtonVariant.Primary) { delete(); confirmDelete = false }
 *     },
 *     dismissButton = {
 *         WeftButton("Cancel", variant = WeftButtonVariant.Text) { confirmDelete = false }
 *     },
 * )
 * ```
 *
 * @param visible whether the dialog is shown.
 * @param onDismissRequest called for a tap outside, back, or an explicit dismiss.
 * @param title dialog title.
 * @param text optional body text.
 * @param confirmButton optional confirming action, normally a primary [WeftButton].
 * @param dismissButton optional dismissing action, normally a text [WeftButton].
 * @param content optional custom body composed below [text] and above the buttons.
 */
@Composable
public fun WeftDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    designSystem().dialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        content = content,
        modifier = modifier,
    )
}

/**
 * Draws a short message above the bottom edge, with an optional action.
 *
 * Use it for feedback after an action that has no dedicated screen: a save that succeeded, a
 * connection that dropped, an undo. The bar keeps clear of the gesture bar and a keyboard when its
 * host is placed by [WeftScaffold].
 */
@Composable
public fun WeftSnackbar(
    data: WeftSnackbarData,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    designSystem().snackbar(data = data, onDismiss = onDismiss, modifier = modifier)
}

/**
 * Hosts the snackbar of [state] and retires it after its duration.
 *
 * Place it in the `snackbarHost` slot of [WeftScaffold]; the scaffold positions it above the bottom
 * bar and the bottom safe area:
 *
 * ```kotlin
 * val snackbar = rememberWeftSnackbarState()
 * WeftScaffold(snackbarHost = { WeftSnackbarHost(snackbar) }) { padding -> ... }
 * snackbar.show("Saved", actionLabel = "Undo", action = { undo() })
 * ```
 */
@Composable
public fun WeftSnackbarHost(
    state: WeftSnackbarState,
    modifier: Modifier = Modifier,
) {
    val data = state.current
    LaunchedEffect(data) {
        if (data == null) return@LaunchedEffect
        val millis = data.duration.durationMillis
        if (millis >= 0) {
            delay(millis)
            if (state.current === data) state.dismiss()
        }
    }
    if (data != null) {
        WeftSnackbar(data = data, onDismiss = state::dismiss, modifier = modifier)
    }
}

/**
 * Queue-free holder of the snackbar a screen currently shows.
 *
 * A screen keeps one state with `rememberWeftSnackbarState()`, passes its host to [WeftScaffold],
 * and calls [show] from an event handler. A newer [show] replaces the current message, which matches
 * how a short feedback bar behaves: only the latest message is worth reading.
 */
public class WeftSnackbarState {
    private var currentData by mutableStateOf<WeftSnackbarData?>(null)

    /** The message being shown, or `null` when the bar is hidden. */
    public val current: WeftSnackbarData?
        get() = currentData

    /**
     * Shows [message], replacing any current bar.
     *
     * @param actionLabel label of the optional action button; requires [action].
     * @param duration how long the bar stays before it dismisses itself.
     * @param action invoked when the user presses the action button; the bar then dismisses.
     */
    public fun show(
        message: String,
        actionLabel: String? = null,
        duration: WeftSnackbarDuration = WeftSnackbarDuration.Short,
        action: (() -> Unit)? = null,
    ) {
        require(message.isNotBlank()) { "A Weft snackbar message must not be blank." }
        require(actionLabel == null || action != null) {
            "A Weft snackbar action label needs an action callback."
        }
        currentData = WeftSnackbarData(
            message = message,
            actionLabel = actionLabel,
            action = action,
            duration = duration,
        )
    }

    /** Hides the current bar. */
    public fun dismiss() {
        currentData = null
    }
}

/** Creates a [WeftSnackbarState] that survives recomposition. */
@Composable
public fun rememberWeftSnackbarState(): WeftSnackbarState = remember { WeftSnackbarState() }

/** One snackbar message and its optional action. */
public class WeftSnackbarData(
    /** Message text. */
    public val message: String,
    /** Label of the optional action button, or `null` for a message-only bar. */
    public val actionLabel: String?,
    /** Action invoked when the user presses the action button. */
    public val action: (() -> Unit)?,
    /** How long the bar stays before it dismisses itself. */
    public val duration: WeftSnackbarDuration,
)

/**
 * How long a snackbar stays visible.
 *
 * [Indefinite] keeps the bar until it is dismissed or replaced, which suits a message the user must
 * acknowledge or an action that must stay reachable.
 */
public enum class WeftSnackbarDuration(
    /** Milliseconds before auto-dismiss, or `-1` to stay until dismissed. */
    public val durationMillis: Long,
) {
    Short(4_000),
    Long(10_000),
    Indefinite(-1),
}
