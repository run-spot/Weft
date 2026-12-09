package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import run.thespot.weft.core.designsystem.WeftActionSheetItem

/**
 * Presents the action sheet as the platform's own, and reports whether it did.
 *
 * Every platform keeps the Compose sheet from [MontageDesignSystem]; this hook exists so iOS can
 * present `UIAlertController` instead. Unlike the glass hooks it is not gated on iOS 26: what an
 * action sheet gains on iOS is the system presentation, and `UIAlertController` has been there since
 * iOS 8, so every supported system gets it (deployment floor 16.1).
 *
 * The hook runs whether or not [visible] is true: UIKit animates the dismissal a screen starts by
 * setting `visible = false`, so the presenter has to receive that state while it is still composed.
 *
 * What the native path owns, and the Compose rows therefore do not promise it:
 *
 * - **The shape follows [anchor].** A rectangle opens a popover pointing at it; `null` opens the
 *   system's centred sheet. UIKit removes the cancel row in a popover because a tap outside cancels,
 *   so a cancel row can be absent while [onDismissRequest] still reports the cancel.
 * - **A dismissal is reported once.** The cancel row and a tap outside a popover both reach
 *   [onDismissRequest] through the presenter, which holds a flag so one tap never reports twice.
 * - **An action choice is not a dismissal.** Choosing a row runs only that row's handler; the screen
 *   closes the sheet the same way it does on the Compose path, by setting `visible = false`.
 *
 * - `iosMain` answers `true` when it found the controller to present from, and `false` when the
 *   composition is not in a window yet, so a screen in a preview or during startup keeps the Compose
 *   sheet instead of losing its choices.
 * - Android, Desktop, and Web answer `false`: their sheet is the Compose sheet.
 */
@Composable
internal expect fun WeftNativeActionSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    actions: List<WeftActionSheetItem>,
    cancelLabel: String,
    anchor: Rect?,
): Boolean
