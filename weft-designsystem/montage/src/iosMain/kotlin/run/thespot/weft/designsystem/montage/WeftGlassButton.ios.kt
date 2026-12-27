@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import kotlinx.cinterop.ExperimentalForeignApi
import run.thespot.weft.core.designsystem.LocalWeftTheme
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftGlassButtonView

/**
 * Draws a Montage button as the system's Liquid Glass button on iOS 26 and newer, and reports
 * whether it did.
 *
 * The glass material belongs to UIKit and has to sit above the Compose canvas, so the label, the
 * tap, and the accessibility element are the façade's. Compose still owns the size: a transparent
 * twin of the label reserves the width and the height the button will occupy, and the UIKit view is
 * laid over exactly that box. Without the twin the overlay would be measured after the fact and the
 * row around it would jump by a frame every time the label changed.
 *
 * The twin is the reason this is a Compose box rather than a bare `UIKitView`: a glass button that
 * asked UIKit for its own size would move its neighbours, and a button inside a `Row` with
 * `weight(1f)` has no intrinsic width of its own to ask for.
 */
@Composable
internal actual fun WeftGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
): Boolean {
    val latestClick by rememberUpdatedState(onClick)
    // The view is created once per button so the material, the label, and the tap survive
    // recomposition. On iOS 16 to 25 it reports no glass and the caller draws its Compose button.
    val button = remember { WeftGlassButtonView({ latestClick() }) }
    if (!button.hasGlass) return false

    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    val isDark = LocalWeftTheme.current.isDark
    // Montage's label size carries the token's sp value; a style with no size of its own falls back
    // to 15 sp rather than handing UIKit a NaN point size.
    val fontSize = typography.label1Medium.fontSize.value
        .takeIf { size -> size.isFinite() && size > 0f } ?: 15f

    Box(modifier = modifier.heightIn(min = MontageGlassButtonMinHeight)) {
        // The measuring twin: same string, same style, same padding, no pixels. It decides the box
        // the material is laid into, in the order Compose measures the caller's layout.
        BasicText(
            text = text,
            style = typography.label1Medium.copy(color = Color.Transparent),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = MontageGlassButtonHorizontalPadding,
                vertical = MontageGlassButtonVerticalPadding,
            ),
        )
        UIKitView(
            factory = { button },
            modifier = Modifier.matchParentSize(),
            update = { view ->
                view.overrideUserInterfaceStyle = isDark.toUiUserInterfaceStyle()
                view.updateText(
                    text,
                    fontSize.toDouble(),
                    enabled,
                    colors.labelNormal.toUiColor(),
                    colors.labelDisable.toUiColor(),
                )
            },
            properties = UIKitInteropProperties(placedAsOverlay = true),
        )
    }
    return true
}


@Composable
internal actual fun WeftGlassIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
): Boolean {
    val latestClick by rememberUpdatedState(onClick)
    val button = remember { WeftGlassButtonView({ latestClick() }) }
    if (!button.hasGlass) return false
    val image = rememberGlassTemplateImage(icon) ?: return false
    val dark = LocalWeftTheme.current.isDark
    val colors = DesignSystemTheme.colors
    val tint = if (enabled) colors.labelNormal else colors.labelDisable
    UIKitView(
        factory = { button },
        modifier = modifier.size(44.dp),
        update = { view ->
            view.overrideUserInterfaceStyle = dark.toUiUserInterfaceStyle()
            view.updateIcon(image, label, enabled, tint.toUiColor())
        },
        properties = UIKitInteropProperties(placedAsOverlay = true),
    )
    return true
}
