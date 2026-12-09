@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import kotlinx.cinterop.ExperimentalForeignApi
import run.thespot.weft.core.designsystem.WeftActionSheetItem
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftActionSheetPresenter

/**
 * Presents the action sheet as the system's `UIAlertController`, and reports whether it did.
 *
 * Unlike the glass hooks there is no availability gate: `UIAlertController` exists on every supported
 * iOS version, and what this path gives a screen is the system presentation, not a material.
 *
 * The anchor is converted here, once: Compose measures in window pixels and UIKit lays out in points,
 * so `density.density` divides the rectangle before the presenter sees it. The presenter receives four
 * numbers and a flag instead of an optional rectangle, because an optional struct has no
 * Objective-C spelling and a zero rectangle with "no anchor" is unambiguous.
 *
 * A composition that is not in a window (a preview, or the first frame of startup) has no controller
 * to present from, and the caller draws the Compose sheet instead of losing its choices. That check
 * runs during composition, so a screen that gains a window later reaches the native sheet the next
 * time it opens one.
 */
@Composable
internal actual fun WeftNativeActionSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    actions: List<WeftActionSheetItem>,
    cancelLabel: String,
    anchor: Rect?,
): Boolean {
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val latestActions by rememberUpdatedState(actions)
    // One presenter per action sheet, so its "reported already" flags and the presented alert survive
    // recomposition.
    val presenter = remember {
        WeftActionSheetPresenter(
            onDismiss = { latestDismiss() },
            onAction = { index -> latestActions.getOrNull(index.toInt())?.onClick?.invoke() },
        )
    }
    val host = topWeftViewController() ?: return false

    val density = LocalDensity.current
    SideEffect {
        if (visible) {
            // Rows are re-described before every present and ignored by a sheet already on screen, so a
            // recomposition cannot rewrite what the user is reading.
            presenter.resetActions()
            actions.forEach { item ->
                presenter.appendActionWithLabel(item.label, item.destructive, item.enabled)
            }
            val scale = density.density.toDouble()
            presenter.presentWithTitle(
                title = title,
                message = message,
                cancelLabel = cancelLabel,
                anchorX = (anchor?.left?.toDouble() ?: 0.0) / scale,
                anchorY = (anchor?.top?.toDouble() ?: 0.0) / scale,
                anchorWidth = (anchor?.width?.toDouble() ?: 0.0) / scale,
                anchorHeight = (anchor?.height?.toDouble() ?: 0.0) / scale,
                hasAnchor = anchor != null,
                from = host,
            )
        } else {
            presenter.dismissAnimated(true)
        }
    }
    return true
}
