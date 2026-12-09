@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertActionKind
import run.thespot.weft.core.designsystem.WeftAlertTextField
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftAlertPresenter

/**
 * Presents the alert as the system's `UIAlertController`, and reports whether it did.
 *
 * Unlike the glass hooks there is no availability gate: `UIAlertController` exists on every supported
 * iOS version, and what this path gives a screen is the system presentation, not a material.
 *
 * There is no anchor to convert here — an alert is a centred card, not a popover — so this file has no
 * pixel-to-point arithmetic at all. The action kinds travel as `0/1/2` rather than as a Swift enum,
 * because an integer is unambiguous across the Objective-C bridge.
 *
 * A composition that is not in a window (a preview, or the first frame of startup) has no controller
 * to present from, and the caller draws the Compose alert instead of losing its question. That check
 * runs during composition, so a screen that gains a window later reaches the native alert the next
 * time it opens one.
 */
@Composable
internal actual fun WeftNativeAlert(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    textFields: List<WeftAlertTextField>,
    actions: List<WeftAlertAction>,
): Boolean {
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val latestFields by rememberUpdatedState(textFields)
    val latestActions by rememberUpdatedState(actions)
    // One presenter per alert, so its "reported already" flags and the presented controller survive
    // recomposition.
    val presenter = remember {
        WeftAlertPresenter(
            onDismiss = { latestDismiss() },
            onAction = { index -> latestActions.getOrNull(index.toInt())?.onClick?.invoke() },
            onTextChange = { index, text ->
                // The bridged block takes a non-optional `String` on the Swift side, which Kotlin/Native
                // imports as `String?`; a field with no text reports the empty string anyway.
                latestFields.getOrNull(index.toInt())?.onValueChange?.invoke(text.orEmpty())
            },
        )
    }
    val host = topWeftViewController() ?: return false

    SideEffect {
        if (visible) {
            // Actions and fields are re-described before every present and ignored by an alert already
            // on screen, so a recomposition cannot rewrite what the user is reading.
            presenter.resetActions()
            actions.forEach { item ->
                presenter.appendActionWithLabel(
                    item.label,
                    when (item.kind) {
                        WeftAlertActionKind.Default -> 0
                        WeftAlertActionKind.Cancel -> 1
                        WeftAlertActionKind.Destructive -> 2
                    },
                    item.enabled,
                    item.preferred,
                )
            }
            presenter.resetTextFields()
            textFields.forEach { field ->
                presenter.appendTextFieldWithPlaceholder(field.placeholder, field.value, field.secure)
            }
            presenter.presentWithTitle(title, message, host)
        } else {
            presenter.dismissAnimated(true)
        }
    }
    return true
}
