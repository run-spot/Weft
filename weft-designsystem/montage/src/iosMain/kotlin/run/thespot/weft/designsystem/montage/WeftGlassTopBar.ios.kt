@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import kotlinx.cinterop.ExperimentalForeignApi
import run.thespot.weft.core.designsystem.WeftTopBarItem
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftGlassTopBarView

/**
 * Draws the Montage top bar as an iOS 26 `UIGlassEffect` material, and reports whether it did.
 *
 * The material has to sit above the Compose canvas to refract the screen behind it, so the bar's
 * content is UIKit's: this function hands the façade the title, the tinted template icons of the
 * [WeftTopBarItem] data, and the token colours, and `WeftGlassKit` draws the title, the controls,
 * their taps, and their accessibility elements. The Compose row stays the fallback for iOS 16 to
 * 25, for a system whose material the façade does not report, and for an icon that will not
 * rasterize, so a screen never loses its only way back.
 *
 * It also draws the scroll-edge stand-in the design asks for: a gradient of the bar's own colour
 * behind the material. UIKit's `UIScrollEdgeElementContainerInteraction` only observes a
 * `UIScrollView`, and Compose scrolls its own canvas, so a Compose gradient is the closest the bar
 * can get to Apple's fade as content passes under it.
 */
@Composable
internal actual fun WeftGlassTopBar(
    title: String,
    leading: WeftTopBarItem?,
    actions: List<WeftTopBarItem>,
    modifier: Modifier,
): Boolean {
    val latestLeading by rememberUpdatedState(leading)
    val latestActions by rememberUpdatedState(actions)
    // The view is created once per bar so the glass material, its control views, and their taps
    // survive recomposition. On iOS 16 to 25 it reports no glass and the caller keeps its row.
    val bar = remember {
        WeftGlassTopBarView(
            { latestLeading?.takeIf { item -> item.enabled }?.onClick?.invoke() },
            { index ->
                latestActions.getOrNull(index)
                    ?.takeIf { item -> item.enabled }
                    ?.onClick
                    ?.invoke()
            },
        )
    }
    if (!bar.hasGlass) return false

    val leadingImage = leading?.let { item -> rememberGlassTemplateImage(item.icon) }
    if (leading != null && leadingImage == null) return false
    val actionImages = actions.map { item -> rememberGlassTemplateImage(item.icon) }
    if (actionImages.any { image -> image == null }) return false

    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    val density = LocalDensity.current
    // The bar reaches the window edge, so the status-bar inset belongs inside its material rather
    // than above it; Compose hands it over in points, which is what UIKit lays out in.
    val topInset = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    // Montage's title size carries the token's sp value; a style with no size of its own falls back
    // to 20 sp rather than handing UIKit a NaN point size.
    val titleSize = typography.title1Bold.fontSize.value
        .takeIf { size -> size.isFinite() && size > 0f } ?: 20f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(MontageTopBarHeight + topInset),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to colors.backgroundNormalNormal.copy(alpha = 0.85f),
                        1f to colors.backgroundNormalNormal.copy(alpha = 0f),
                    ),
                ),
        )
        UIKitView(
            factory = { bar },
            modifier = Modifier.matchParentSize(),
            update = { view ->
                view.updateTextWithTitle(
                    title,
                    titleSize.toDouble(),
                    topInset.value.toDouble(),
                    colors.labelNormal.toUiColor(),
                )
                view.updateLeadingWithIcon(
                    leadingImage,
                    leading?.contentDescription,
                    leading?.enabled ?: false,
                    colors.labelNormal.toUiColor(),
                    colors.labelDisable.toUiColor(),
                )
                view.resetActions()
                actions.forEachIndexed { index, item ->
                    val icon = actionImages[index] ?: return@forEachIndexed
                    view.appendActionWithIcon(icon, item.contentDescription, item.enabled)
                }
            },
            properties = UIKitInteropProperties(placedAsOverlay = true),
        )
    }
    return true
}
