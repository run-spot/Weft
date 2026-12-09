package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertTextField

/**
 * Presents the alert as the platform's own, and reports whether it did.
 *
 * Every platform keeps the Compose alert from [MontageDesignSystem]; this hook exists so iOS can
 * present `UIAlertController` instead. Like the action sheet's hook it is not gated on iOS 26: what an
 * alert gains on iOS is the system presentation, its text fields, and its accessibility, and
 * `UIAlertController` has been there since iOS 8, so every supported system gets it (deployment floor
 * 16.1).
 *
 * The hook runs whether or not [visible] is true: UIKit animates the dismissal a screen starts by
 * setting `visible = false`, so the presenter has to receive that state while it is still composed.
 *
 * What the native path owns, and the Compose body therefore does not promise:
 *
 * - **The alert cannot be dismissed without answering.** There is no tap-outside dismissal, so
 *   [onDismissRequest] is never called by the system; a cancel action's handler is the way out.
 * - **An action choice is not a dismissal.** Choosing an action runs only that action's handler.
 * - **Text fields are the caller's state.** Every edit reaches [WeftAlertTextField.onValueChange],
 *   read from the field UIKit is editing, so the values an action reads are the ones on screen.
 *
 * - `iosMain` answers `true` when it found the controller to present from, and `false` when the
 *   composition is not in a window yet, so a screen in a preview or during startup keeps the Compose
 *   alert instead of losing its question.
 * - Android, Desktop, and Web answer `false`: their alert is the Compose alert.
 */
@Composable
internal expect fun WeftNativeAlert(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    textFields: List<WeftAlertTextField>,
    actions: List<WeftAlertAction>,
): Boolean
