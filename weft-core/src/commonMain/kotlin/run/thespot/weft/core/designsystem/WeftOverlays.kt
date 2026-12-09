package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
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
 * One choice in a [WeftActionSheet].
 *
 * An action sheet's rows are text, a destructiveness, an enabled flag, and a handler, because that is
 * all a system action sheet draws: `UIAlertAction` has a title, a style, and an enabled flag and no
 * image at all, so an icon here would be silently dropped on iOS. An action that needs a glyph, a
 * subtitle, or a toggle belongs in a [WeftBottomSheet] built from [WeftListItem].
 *
 * @param label the row's text; the caller supplies it in the app's language.
 * @param destructive `true` draws the row in the error colour, the way a delete or a remove reads.
 * @param enabled `false` draws the row in the disabled colour and ignores taps.
 * @param onClick invoked when the row is chosen. Choosing a row does not dismiss the sheet by
 *   itself: the screen decides, by setting `visible = false` in the handler or leaving it open.
 */
public class WeftActionSheetItem(
    public val label: String,
    public val destructive: Boolean = false,
    public val enabled: Boolean = true,
    public val onClick: () -> Unit,
)

/**
 * Draws a modal action sheet: a short list of choices for the current context.
 *
 * An action sheet ends in a choice or a cancel. Content, inputs, and anything that needs more than a
 * line belong in [WeftBottomSheet], and a two-button decision belongs in [WeftDialog].
 *
 * **On iOS with the Montage design system** the sheet is the system's own `UIAlertController`, from
 * iOS 16.1 up: what a screen gains is the system presentation, not a material, so every supported iOS
 * version shows it. Its shape depends on [anchor]:
 *
 * - **With an [anchor]** it opens as a popover pointing at that rectangle. UIKit does not draw the
 *   cancel row in a popover — a tap anywhere outside has the same effect as cancel — so the cancel
 *   row can disappear there while every action and the cancel still report what they promise.
 * - **Without an anchor** the system draws a centred sheet that keeps the cancel row. iOS 26 centres
 *   this sheet instead of sliding it up from the bottom edge.
 *
 * On every other platform, and on iOS when the screen is not in a window yet, the sheet is the design
 * system's own bottom sheet with the same rows: a title, an optional message, the actions, and the
 * cancel row last. The differences a screen can observe:
 *
 * - a tap outside dismisses both, and both report it through [onDismissRequest] exactly once;
 * - choosing an action runs only that action's [WeftActionSheetItem.onClick];
 * - setting [visible] to `false` dismisses the sheet without reporting a dismissal.
 *
 * ```kotlin
 * var actionsOpen by remember { mutableStateOf(false) }
 * var anchor by remember { mutableStateOf<Rect?>(null) }
 * WeftButton("More", modifier = Modifier.onGloballyPositioned { anchor = it.boundsInWindow() }) {
 *     actionsOpen = true
 * }
 * WeftActionSheet(
 *     visible = actionsOpen,
 *     onDismissRequest = { actionsOpen = false },
 *     actions = listOf(
 *         WeftActionSheetItem("Change provider") { openChooser(); actionsOpen = false },
 *         WeftActionSheetItem("Remove provider", destructive = true) { confirmRemove = true },
 *     ),
 *     cancelLabel = "Cancel",
 *     anchor = anchor,
 * )
 * ```
 *
 * @param visible whether the sheet is shown; changing it to `false` dismisses it on every platform.
 * @param onDismissRequest called when the user cancels: the cancel row, a tap outside on a platform
 *   where that cancels, or Android back. It is not called when an action is chosen.
 * @param actions the choices, in display order. At least one is required.
 * @param cancelLabel the cancel row's label; the caller supplies it in the app's language.
 * @param title an optional heading above the message, for example the object the actions apply to.
 * @param message an optional sentence of explanation under the title.
 * @param anchor the window rectangle the sheet should point at, normally the control that opened it,
 *   or `null` for a centred sheet. Take it from `Modifier.onGloballyPositioned { it.boundsInWindow() }`;
 *   the value is in window pixels and is converted to the platform's points for you.
 */
@Composable
public fun WeftActionSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<WeftActionSheetItem>,
    cancelLabel: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    anchor: Rect? = null,
) {
    require(actions.isNotEmpty()) { "A Weft action sheet needs at least one action." }
    require(cancelLabel.isNotBlank()) { "A Weft action sheet needs a cancel label." }
    require(actions.all { item -> item.label.isNotBlank() }) {
        "A Weft action sheet action needs a label."
    }
    designSystem().actionSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = title,
        message = message,
        actions = actions,
        cancelLabel = cancelLabel,
        anchor = anchor,
        modifier = modifier,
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
