@file:OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UIImageRenderingMode

/**
 * The icon raster is encoded once per icon at 3x the 24 pt drawing size, which is the sharpest of
 * the scales an iPhone renders. Both glass bars draw it into a 24 pt square, so the exact pixel
 * count only affects sharpness, never layout.
 */
private const val GlassIconPixels = 72

/**
 * Rasterizes one vector icon into a template image a glass bar tints per state, and remembers it.
 *
 * The image is drawn in white and handed over as `.alwaysTemplate`, so the bar recolours the same
 * mask for the unselected, selected, and disabled tints instead of asking Compose to redraw the
 * icon on every selection change. Both the bottom bar and the top bar take their icons this way.
 */
@Composable
internal fun rememberGlassTemplateImage(icon: ImageVector): UIImage? {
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
        UIImage(data = data).imageWithRenderingMode(UIImageRenderingMode.UIImageRenderingModeAlwaysTemplate)
    }
} catch (failure: Throwable) {
    // An icon that cannot rasterize falls back to the Compose bar rather than drawing an empty
    // control: the bar carries the screen's only way back on many screens.
    null
}

/** One token colour as the UIKit colour a glass bar tints its icons and labels with. */
internal fun Color.toUiColor(): UIColor = UIColor(
    red = red.toDouble(),
    green = green.toDouble(),
    blue = blue.toDouble(),
    alpha = alpha.toDouble(),
)
