@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import kotlinx.cinterop.ExperimentalForeignApi
import run.thespot.weft.core.designsystem.LocalWeftBarLeavingScene
import run.thespot.weft.core.designsystem.WeftNavItem
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftGlassBar

/**
 * Draws the Montage bottom bar as an iOS 26 `UIGlassEffect` material, and reports whether it did.
 *
 * The material has to sit above the Compose canvas to refract the screen behind it, so the bar's
 * content is UIKit's: this function hands the façade the labels, the tinted template icons, and the
 * token colours, and the `WeftGlassKit` view draws the icons, labels, taps, and accessibility
 * elements. The Compose bar stays the fallback for iOS 16 to 25, for a system whose material the
 * façade does not report, and for an icon that will not rasterize, so a screen never loses its
 * only navigation.
 *
 * The height this function reserves is the façade's, not the Compose bar's: iOS 26 draws the bar as
 * a floating capsule 21 pt above the window edge, so it needs its own box rather than the 56 dp
 * strip the Compose bar fills edge to edge. `heightWithBottomInset` is the one place that box is
 * calculated, and the UIKit view lays its capsule out inside the same box.
 */
@Composable
internal actual fun WeftGlassBottomBar(
    items: List<WeftNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean {
    val latestOnSelect by rememberUpdatedState(onSelect)
    // The view is created once per bar so the glass material, its item views, and their taps
    // survive recomposition. On iOS 16 to 25 it reports no glass and the caller keeps its bar.
    val bar = remember { WeftGlassBar({ index -> latestOnSelect(index) }) }
    if (!bar.hasGlass) return false

    val icons = items.map { item -> rememberGlassTemplateImage(item.icon) }
    if (icons.any { icon -> icon == null }) return false

    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    val density = LocalDensity.current
    // The glass reaches the window edge, so the gesture bar's inset belongs inside the bar rather
    // than under the content; Compose hands it over in points, which is what UIKit lays out in.
    val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    // Montage's caption size carries the token's sp value; a style with no size of its own falls
    // back to 12 sp rather than handing UIKit a NaN point size.
    val captionSize = typography.caption1Regular.fontSize.value
    val labelSize = if (captionSize.isFinite() && captionSize > 0f) captionSize else 12f

    // The capsule is a platform view, so the scene's transition cannot fade it with its screen the
    // way it fades a Compose bar. When the host says this scene is leaving, the bar fades its own
    // view: with two bars at the same coordinates for a frame, the outgoing one is the one that goes.
    val leavingScene = LocalWeftBarLeavingScene.current
    val sceneExitAlpha by animateFloatAsState(
        targetValue = if (leavingScene) 0f else 1f,
        animationSpec = tween(durationMillis = WeftGlassBarSceneExitMillis),
        label = "weftGlassBottomBarSceneExit",
    )

    UIKitView(
        factory = { bar },
        modifier = modifier
            .fillMaxWidth()
            .height(bar.heightWithBottomInset(bottomInset.value.toDouble()).toFloat().dp),
        update = { view ->
            view.alpha = sceneExitAlpha.toDouble()
            // The badge's fill and text are the leaf's negative tokens — Montage's colour scheme
            // names the error colour `statusNegative` and its content `staticWhite`: the mark says
            // how much is waiting, which is the one thing a bar ever draws in red.
            view.updateBadgeWithContainerColor(
                colors.statusNegative.toUiColor(),
                colors.staticWhite.toUiColor(),
            )
            view.resetItems()
            items.forEachIndexed { index, item ->
                val icon = icons[index] ?: return@forEachIndexed
                view.appendItemWithLabel(item.label, icon, item.enabled, item.badge)
            }
            view.updateSelectionWithIndex(
                selectedIndex,
                colors.labelAlternative.toUiColor(),
                colors.primaryNormal.toUiColor(),
                colors.labelDisable.toUiColor(),
                labelSize.toDouble(),
                bottomInset.value.toDouble(),
            )
        },
        properties = UIKitInteropProperties(placedAsOverlay = true),
    )
    return true
}
