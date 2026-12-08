@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIImage
import platform.UIKit.UIImageRenderingMode
import platform.UIKit.UIColor
import run.thespot.weft.core.designsystem.WeftNavItem
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftGlassBar

/**
 * The icon raster is encoded once per icon at 3x the 24 pt drawing size, which is the sharpest of
 * the scales an iPhone renders. The bar draws it into a 24 pt square, so the exact pixel count only
 * affects sharpness, never layout.
 */
private const val GlassIconPixels = 72

/**
 * Draws the Montage bottom bar as an iOS 26 `UIGlassEffect` material, and reports whether it did.
 *
 * The material has to sit above the Compose canvas to refract the screen behind it, so the bar's
 * content is UIKit's: this function hands the façade the labels, the tinted template icons, and the
 * token colours, and the `WeftGlassKit` view draws the icons, labels, taps, and accessibility
 * elements. The Compose bar stays the fallback for iOS 16 to 25, for a system whose material the
 * façade does not report, and for an icon that will not rasterize, so a screen never loses its
 * only navigation.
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

    val icons = items.map { item -> rememberGlassIcon(item.icon) }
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

    UIKitView(
        factory = { bar },
        modifier = modifier
            .fillMaxWidth()
            .height(MontageBottomBarHeight + bottomInset),
        update = { view ->
            view.resetItems()
            items.forEachIndexed { index, item ->
                val icon = icons[index] ?: return@forEachIndexed
                view.appendItemWithLabel(item.label, icon, item.enabled)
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

/** One token colour as the UIKit colour the bar tints its icons and labels with. */
private fun Color.toUiColor(): UIColor = UIColor(
    red = red.toDouble(),
    green = green.toDouble(),
    blue = blue.toDouble(),
    alpha = alpha.toDouble(),
)

/**
 * Rasterizes one vector icon into a template image the bar tints per state, and remembers it.
 *
 * The image is drawn in white and handed over as `.alwaysTemplate`, so the bar recolours the same
 * mask for the unselected, selected, and disabled tints instead of asking Compose to redraw the
 * icon on every selection change.
 */
@Composable
private fun rememberGlassIcon(icon: ImageVector): UIImage? {
    val density = LocalDensity.current
    val painter = rememberVectorPainter(icon)
    return remember(painter, density) {
        painter.toTemplateImage(density)
    }
}

/** Draws the painter into a transparent bitmap and returns it as a template `UIImage`, or null. */
private fun Painter.toTemplateImage(density: Density): UIImage? = try {
    val side = GlassIconPixels.toFloat()
    val bitmap = ImageBitmap(GlassIconPixels, GlassIconPixels)
    CanvasDrawScope().draw(
        density = density,
        layoutDirection = LayoutDirection.Ltr,
        canvas = Canvas(bitmap),
        size = Size(side, side),
    ) {
        with(this@toTemplateImage) {
            draw(Size(side, side), colorFilter = ColorFilter.tint(Color.White))
        }
    }
    val png = Image.makeFromBitmap(bitmap.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)
    val bytes = png?.bytes
    if (bytes == null || bytes.isEmpty()) {
        null
    } else {
        val data: NSData = bytes.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        }
        UIImage(data = data)?.imageWithRenderingMode(UIImageRenderingMode.UIImageRenderingModeAlwaysTemplate)
    }
} catch (failure: Throwable) {
    // An icon that cannot rasterize falls back to the Compose bar rather than drawing an empty
    // destination: the bar is the screen's only route switch.
    null
}
