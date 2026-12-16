package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.delay

/**
 * Draws a modal bottom sheet from the bottom edge of the screen.
 *
 * The sheet is a modal surface: the content behind it is dimmed, a tap outside dismisses it,
 * dragging its handle (or the sheet itself, where the leaf draws no handle) down past the leaf's
 * threshold dismisses it, and Android back and the iOS swipe/back affordance call
 * [onDismissRequest]. The content is laid out in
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
 * ### State while the sheet is open, closed, and swapped
 *
 * A sheet that is closed leaves the composition, so a plain `remember` inside [content] starts over
 * the next time the sheet opens - that is Compose's rule, and it is the reason a filter sheet used to
 * forget its switches when a screen opened a second sheet, or reopened the first one. Passing a
 * [stateKey] fixes that for the values that matter: the sheet keeps everything the content stores
 * with `rememberSaveable` under that key, restores it when the same key is shown again, and keeps
 * separate keys apart. A screen with three sheets therefore gives each one its own key, and switching
 * between them no longer clears the others.
 *
 * ```kotlin
 * WeftBottomSheet(
 *     visible = sheet == Sheet.Filters,
 *     onDismissRequest = { sheet = null },
 *     stateKey = Sheet.Filters,       // survives closing and reopening this sheet
 * ) {
 *     var minStars by rememberSaveable { mutableIntStateOf(0) }
 *     ...
 * }
 * ```
 *
 * Without a [stateKey] the sheet behaves as it always has: nothing is kept, and every open starts
 * from the content's initial values. A sheet whose whole form is a destination in Navigation 3 is the
 * other way to keep it: `WeftSheetSceneStrategy` in `:weft-navigation` presents a route as this sheet
 * and the navigation entry's own saved state carries it across dismissal.
 *
 * @param visible whether the sheet is shown; changing it to `false` dismisses it on every platform.
 * @param onDismissRequest called when the user dismisses the sheet: a scrim tap, a downward
 *   handle drag, Android back, or the system sheet's grabber or downward swipe.
 * @param stateKey identity under which the content's `rememberSaveable` values are kept across
 *   dismissal and sheet swaps; `null` keeps nothing between openings.
 * @param content sheet content, laid out in a column.
 */
@Composable
public fun WeftBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    stateKey: Any? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The holder lives above the design system's visibility check, so it outlives the sheet's
    // composition: closing the sheet saves the provider's values and reopening the same key restores
    // them. The leaf still decides *how* a sheet is drawn; this only decides what a sheet remembers.
    val stateHolder = rememberSaveableStateHolder()
    designSystem().bottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        if (stateKey == null) {
            content()
        } else {
            stateHolder.SaveableStateProvider(stateKey) {
                content()
            }
        }
    }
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
 * What a [WeftAlertAction] reads as in a system alert.
 */
public enum class WeftAlertActionKind {
    /** An ordinary action. */
    Default,

    /**
     * The alert's cancel action. UIKit draws it differently and keeps at most one.
     *
     * An alert cannot be dismissed without an action (tapping outside does nothing), so a cancel
     * action is the only way for a person to walk away: include one whenever the alert offers a
     * choice, and always beside a destructive action, as the guidelines ask.
     */
    Cancel,

    /** An action that deletes or removes something people did not deliberately choose. */
    Destructive,
}

/**
 * One action in a [WeftAlertDialog].
 *
 * The action carries a label, a kind, an enabled flag, a preferred flag, and a handler, because that
 * is all a system alert draws: `UIAlertAction` has a title, a style, and an enabled flag and no image
 * at all, so an icon here would be silently dropped on iOS. An action that needs a glyph or a
 * subtitle belongs in a [WeftBottomSheet].
 *
 * @param label the action's text; the caller supplies it in the app's language.
 * @param onClick invoked when the action is chosen. Choosing an action is not a dismissal: the screen
 *   closes the alert by setting `visible = false` in the handler, the same way it does on the Compose
 *   path.
 * @param kind how the action reads: ordinary, the cancel action, or destructive.
 * @param enabled `false` greys the action and ignores taps.
 * @param preferred `true` marks this action as the one the system emphasises. At most one action may
 *   be preferred, and a cancel action cannot be: UIKit highlights the preferred action instead of the
 *   cancel one, and a hardware Return key triggers it.
 */
public class WeftAlertAction(
    public val label: String,
    public val onClick: () -> Unit,
    public val kind: WeftAlertActionKind = WeftAlertActionKind.Default,
    public val enabled: Boolean = true,
    public val preferred: Boolean = false,
)

/**
 * One editable field in a [WeftAlertDialog].
 *
 * The value is the caller's state, like [WeftTextField]: every keystroke is reported through
 * [onValueChange] on every platform, so an action's handler can read the current text from the state
 * it already owns. Values are pushed into the system alert only when it is presented, so a
 * recomposition cannot overwrite what someone is typing.
 *
 * An alert stacks its fields in the order given. A system alert accepts fields only in its alert
 * style — which is the only style this component presents.
 *
 * @param value the field's current text.
 * @param onValueChange called with the new text on every edit.
 * @param placeholder the hint shown while the field is empty; the caller supplies it in the app's
 *   language.
 * @param secure `true` masks the text, the way a password field does.
 */
public class WeftAlertTextField(
    public val value: String,
    public val onValueChange: (String) -> Unit,
    public val placeholder: String = "",
    public val secure: Boolean = false,
)

/**
 * Draws a modal alert: a title, an optional message, optional fields, and up to a few actions.
 *
 * An alert interrupts and asks for one answer. A list of choices for the current context belongs in
 * [WeftActionSheet]; content, inputs with a life of their own, and anything taller than a few lines
 * belong in [WeftBottomSheet]; a dialog whose body is arbitrary Compose stays in [WeftDialog].
 *
 * **On iOS with the Montage design system** the alert is the system's own `UIAlertController`
 * (`.alert` style) from iOS 16.1 up. iOS 26 draws it with the system's glass material and its own
 * layout; earlier versions draw the same alert without the material. Either way the alert's
 * presentation, its text fields, its Dynamic Type, and its VoiceOver order are the system's, and an
 * app cannot restyle them.
 *
 * **The system alert cannot be dismissed without answering.** Tapping outside does nothing, so a
 * cancel action is the only way out: give one whenever the alert offers a choice, and always beside a
 * destructive action. On every other platform the alert is this leaf's dialog, which also closes on
 * Android back and reports it through [onDismissRequest].
 *
 * An action's [WeftAlertAction.onClick] runs only that action: choosing an action is not a dismissal,
 * and the screen closes the alert by setting [visible] to `false`. Setting [visible] to `false`
 * dismisses without reporting anything.
 *
 * ```kotlin
 * var renameOpen by remember { mutableStateOf(false) }
 * var name by remember { mutableStateOf("Untitled") }
 * WeftAlertDialog(
 *     visible = renameOpen,
 *     onDismissRequest = { renameOpen = false },
 *     title = "Rename this drive",
 *     message = "The name is only shown to you.",
 *     textFields = listOf(
 *         WeftAlertTextField(value = name, onValueChange = { name = it }, placeholder = "Name"),
 *     ),
 *     actions = listOf(
 *         WeftAlertAction("Cancel", { renameOpen = false }, WeftAlertActionKind.Cancel),
 *         WeftAlertAction("Save", { save(name); renameOpen = false }, preferred = true),
 *     ),
 * )
 * ```
 *
 * @param visible whether the alert is shown; changing it to `false` dismisses it on every platform.
 * @param onDismissRequest called when the alert is dismissed without an action: Android back, a tap
 *   outside on a platform where that dismisses, or a programmatic dismissal the platform reports. The
 *   system alert on iOS never calls it — see above.
 * @param actions the actions, in display order. At least one is required, at most one may be a
 *   [WeftAlertActionKind.Cancel], and at most one may be preferred.
 * @param title the alert's heading; at least one of [title] and [message] is required.
 * @param message an optional sentence of explanation under the title.
 * @param textFields fields stacked under the message, in order; empty for a plain confirmation.
 */
@Composable
public fun WeftAlertDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<WeftAlertAction>,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    textFields: List<WeftAlertTextField> = emptyList(),
) {
    require(actions.isNotEmpty()) { "A Weft alert needs at least one action." }
    require(actions.all { it.label.isNotBlank() }) { "A Weft alert action needs a label." }
    require(actions.count { it.kind == WeftAlertActionKind.Cancel } <= 1) {
        "A Weft alert takes at most one cancel action."
    }
    require(actions.count { it.preferred } <= 1) { "A Weft alert takes at most one preferred action." }
    require(actions.none { it.preferred && it.kind == WeftAlertActionKind.Cancel }) {
        "A Weft alert cannot prefer its cancel action: the system emphasises the preferred action " +
            "instead of it."
    }
    require(title != null || message != null) { "A Weft alert needs a title or a message." }
    designSystem().alertDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = title,
        message = message,
        textFields = textFields,
        actions = actions,
        modifier = modifier,
    )
}

/**
 * Asks for one decision: a confirm action and a cancel action.
 *
 * This is the shape most screens need, so it is a function rather than a second contract member: it
 * builds a [WeftAlertDialog] with the cancel action first and the confirm action preferred. Use
 * [WeftAlertDialog] directly for three actions, for text fields, or for a different emphasis.
 *
 * The cancel action's handler is [onDismissRequest], which is what makes this wrapper the way to
 * migrate a two-button [WeftDialog]: the system alert on iOS never dismisses without an action, so a
 * screen that only reads [onDismissRequest] would otherwise never hear about a cancel there.
 *
 * @param confirmLabel the confirming action's text ("Delete", "Sign out"); prefer a verb over "OK".
 * @param onConfirm invoked when the confirm action is chosen.
 * @param dismissLabel the cancel action's text; the caller supplies it in the app's language
 *   ("Cancel").
 * @param destructive `true` draws the confirm action in the error colour and does not mark it as
 *   preferred, because the guidelines ask a destructive action not to be the one a Return key fires.
 */
@Composable
public fun WeftConfirmDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    destructive: Boolean = false,
) {
    WeftAlertDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title,
        message = text,
        actions = listOf(
            WeftAlertAction(dismissLabel, onDismissRequest, WeftAlertActionKind.Cancel),
            WeftAlertAction(
                label = confirmLabel,
                onClick = onConfirm,
                kind = if (destructive) {
                    WeftAlertActionKind.Destructive
                } else {
                    WeftAlertActionKind.Default
                },
                preferred = !destructive,
            ),
        ),
    )
}

/**
 * Draws a modal dialog for a confirmation or a short decision.
 *
 * The body is a composable slot. For a title, a message, plain fields, and a few actions, use
 * [WeftAlertDialog], which a platform can present as its own system alert.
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
