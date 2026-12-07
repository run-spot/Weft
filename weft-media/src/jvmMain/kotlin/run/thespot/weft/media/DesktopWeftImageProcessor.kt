package run.thespot.weft.media

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Creates the Desktop processor, which decodes and encodes through the JDK's ImageIO. */
public actual fun createWeftImageProcessor(): WeftImageProcessor = DesktopWeftImageProcessor()

/**
 * The Desktop image processor.
 *
 * ImageIO ships with the JDK, so a Desktop build can resize and re-encode without adding a
 * dependency. It has no WebP encoder in a stock JDK, so a WebP transform reports
 * [WeftMediaFailureReason.UnsupportedFormat] rather than writing JPEG bytes under a WebP name.
 * Transparency is flattened onto an opaque background because the default encoding is JPEG.
 */
internal class DesktopWeftImageProcessor : WeftImageProcessor {
    override suspend fun process(
        bytes: ByteArray,
        transform: WeftImageTransform,
        sourceMimeType: String?,
    ): WeftProcessedImage = withContext(Dispatchers.Default) {
        if (transform.format == WeftImageFormat.WebP) {
            throw WeftMediaException(
                reason = WeftMediaFailureReason.UnsupportedFormat,
                message = "The JDK ImageIO has no WebP encoder; ask for Jpeg or Png on Desktop.",
            )
        }

        val source = ImageIO.read(ByteArrayInputStream(bytes))
            ?: throw WeftMediaException(
                reason = WeftMediaFailureReason.CouldNotDecode,
                message = "The bytes are not an image ImageIO can read " +
                    "(${bytes.size} bytes of ${sourceMimeType ?: "unknown type"}).",
            )
        val sourceSize = WeftImageSize(source.width, source.height)
        val target = transform.scaledSizeOf(sourceSize.width, sourceSize.height)
        // A JPEG has no alpha channel, so an image that keeps its size still has to be redrawn
        // onto an opaque surface; passing an ARGB image straight to the writer fails with
        // "Bogus input colorspace". A PNG keeps its alpha and can be written as it arrived.
        val rendered = if (
            target.width == sourceSize.width &&
            target.height == sourceSize.height &&
            transform.format != WeftImageFormat.Jpeg
        ) {
            source
        } else {
            flattenOntoOpaqueCanvas(source, target)
        }

        val output = ByteArrayOutputStream()
        when (transform.format) {
            WeftImageFormat.Jpeg -> writeJpeg(rendered, transform.quality, output)
            WeftImageFormat.Png -> {
                if (!ImageIO.write(rendered, "png", output)) {
                    throw WeftMediaException(
                        reason = WeftMediaFailureReason.PlatformFailure,
                        message = "This JDK has no PNG writer.",
                    )
                }
            }
            WeftImageFormat.WebP -> error("WebP is rejected before decoding.")
        }

        WeftProcessedImage(
            bytes = output.toByteArray(),
            mimeType = transform.format.mimeType,
            size = target,
            sourceSize = sourceSize,
        )
    }

    /** Draws [source] onto an opaque RGB image of [target], which JPEG can encode. */
    private fun flattenOntoOpaqueCanvas(source: BufferedImage, target: WeftImageSize): BufferedImage {
        val scaled = BufferedImage(target.width, target.height, BufferedImage.TYPE_INT_RGB)
        val graphics = scaled.createGraphics()
        try {
            graphics.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR,
            )
            graphics.setRenderingHint(
                RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY,
            )
            graphics.drawImage(source, 0, 0, target.width, target.height, null)
        } finally {
            graphics.dispose()
        }
        return scaled
    }

    /** Writes [image] as JPEG with the requested quality. */
    private fun writeJpeg(
        image: BufferedImage,
        quality: Int,
        output: ByteArrayOutputStream,
    ) {
        val writer = ImageIO.getImageWritersByFormatName("jpeg").asSequence().firstOrNull()
            ?: throw WeftMediaException(
                reason = WeftMediaFailureReason.PlatformFailure,
                message = "This JDK has no JPEG writer.",
            )
        try {
            MemoryCacheImageOutputStream(output).use { stream ->
                writer.output = stream
                val parameter = writer.defaultWriteParam.apply {
                    compressionMode = ImageWriteParam.MODE_EXPLICIT
                    setCompressionQuality(quality / 100f)
                }
                writer.write(null, IIOImage(image, null, null), parameter)
            }
        } finally {
            writer.dispose()
        }
    }
}
