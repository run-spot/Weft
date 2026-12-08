@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.media

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePNGRepresentation

/** Creates the iOS processor, which decodes and encodes through [UIImage]. */
public actual fun createWeftImageProcessor(): WeftImageProcessor = IosWeftImageProcessor()

/**
 * The iOS image processor.
 *
 * `UIImage` decodes the bytes and applies the EXIF orientation when it draws, so a camera photo
 * comes out upright without a separate orientation pass. The image is redrawn into a renderer of
 * the requested size with a scale of 1, which keeps the output in pixels rather than points, and
 * then encoded with `UIImageJPEGRepresentation` or `UIImagePNGRepresentation`.
 *
 * iOS has no WebP encoder in UIKit, so a WebP transform reports
 * [WeftMediaFailureReason.UnsupportedFormat] instead of writing JPEG bytes under a WebP name.
 */
internal class IosWeftImageProcessor : WeftImageProcessor {
    override suspend fun process(
        bytes: ByteArray,
        transform: WeftImageTransform,
        sourceMimeType: String?,
    ): WeftProcessedImage = withContext(Dispatchers.Default) {
        if (transform.format == WeftImageFormat.WebP) {
            throw WeftMediaException(
                reason = WeftMediaFailureReason.UnsupportedFormat,
                message = "UIKit has no WebP encoder; ask for Jpeg or Png on iOS.",
            )
        }
        if (bytes.isEmpty()) {
            throw WeftMediaException(
                reason = WeftMediaFailureReason.CouldNotDecode,
                message = "The image bytes are empty.",
            )
        }

        val image = UIImage(data = bytes.toWeftNSData())
        val sourceSize = image.pixelSize()
        if (sourceSize.width <= 0 || sourceSize.height <= 0) {
            throw WeftMediaException(
                reason = WeftMediaFailureReason.CouldNotDecode,
                message = "UIKit could not decode the bytes " +
                    "(${bytes.size} bytes of ${sourceMimeType ?: "unknown type"}).",
            )
        }
        val target = transform.scaledSizeOf(sourceSize.width, sourceSize.height)
        val rendered = if (target == sourceSize) image else image.redrawn(target)
        // Measure what the redraw produced instead of assuming it matched the request: the pixel
        // size reported to the app has to be the pixel size of the bytes it receives, so a renderer
        // that ever wrote at another scale cannot leave the two disagreeing.
        val encodedSize = if (target == sourceSize) sourceSize else rendered.pixelSize()

        val encoded = when (transform.format) {
            WeftImageFormat.Jpeg ->
                UIImageJPEGRepresentation(rendered, transform.quality / 100.0)
            WeftImageFormat.Png -> UIImagePNGRepresentation(rendered)
            WeftImageFormat.WebP -> error("WebP is rejected before decoding.")
        } ?: throw WeftMediaException(
            reason = WeftMediaFailureReason.PlatformFailure,
            message = "UIKit could not encode the image as ${transform.format.mimeType}.",
        )

        WeftProcessedImage(
            bytes = encoded.toWeftByteArray(),
            mimeType = transform.format.mimeType,
            size = encodedSize,
            sourceSize = sourceSize,
        )
    }

    /** The image's size in pixels, which differs from `size` only when the image carries a scale. */
    private fun UIImage.pixelSize(): WeftImageSize {
        val scale = this.scale
        val size = this.size.useContents {
            WeftImageSize(
                width = (this.width * scale).toInt(),
                height = (this.height * scale).toInt(),
            )
        }
        return size
    }

    /** Redraws the image into [target] pixels, applying its orientation on the way. */
    private fun UIImage.redrawn(target: WeftImageSize): UIImage {
        val bounds = CGRectMake(
            x = 0.0,
            y = 0.0,
            width = target.width.toDouble(),
            height = target.height.toDouble(),
        )
        val rendererSize = CGSizeMake(
            width = target.width.toDouble(),
            height = target.height.toDouble(),
        )
        // A renderer's default format carries the screen's scale (3.0 on a modern iPhone), and the
        // renderer multiplies everything it draws by that scale: asking for 2048 points wrote a
        // 6144-pixel image whose width and height no longer matched what the app was told. Pinning
        // the scale to 1 keeps the rect, the renderer, and the encoded pixels in the same unit.
        val format = UIGraphicsImageRendererFormat().apply { scale = 1.0 }
        return UIGraphicsImageRenderer(size = rendererSize, format = format).imageWithActions {
            this@redrawn.drawInRect(bounds)
        }
    }
}
