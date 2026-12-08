@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.media

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.test.runTest
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIRectFill
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Pins the iOS processor's platform rules without needing a device.
 *
 * A simulator can run these: the WebP refusal happens before UIKit is asked to decode anything, so
 * the test proves that iOS reports the format it cannot encode instead of writing JPEG bytes under
 * a WebP name, and the resize test draws its own input so it can measure the pixels it gets back.
 */
class IosWeftImageProcessorTest {
    @Test
    fun aResizedImageIsEncodedAtTheRequestedPixelSize() = runTest {
        val processor = createWeftImageProcessor()

        val result = processor.process(
            bytes = jpegBytes(width = 4000, height = 3000),
            transform = WeftImageTransform(maxDimensionPx = 2048),
        )

        // The reported size and the encoded pixels have to agree: a renderer format left at the
        // device scale reported 2048x1536 while writing 6144x4608 pixels on a 3x screen.
        assertEquals(WeftImageSize(2048, 1536), result.size)
        assertEquals(WeftImageSize(2048, 1536), decodedPixelSize(result.bytes))
        assertEquals(WeftImageSize(4000, 3000), result.sourceSize)
    }

    @Test
    fun anImageThatAlreadyFitsKeepsItsPixelSize() = runTest {
        val processor = createWeftImageProcessor()

        val result = processor.process(
            bytes = jpegBytes(width = 1024, height = 768),
            transform = WeftImageTransform(maxDimensionPx = 2048),
        )

        assertEquals(WeftImageSize(1024, 768), result.size)
        assertEquals(WeftImageSize(1024, 768), decodedPixelSize(result.bytes))
    }

    @Test
    fun aPngTransformKeepsTheRequestedPixelSize() = runTest {
        val processor = createWeftImageProcessor()

        val result = processor.process(
            bytes = jpegBytes(width = 3000, height = 4000),
            transform = WeftImageTransform(maxDimensionPx = 2048, format = WeftImageFormat.Png),
        )

        assertEquals(WeftImageSize(1536, 2048), result.size)
        assertEquals(WeftImageSize(1536, 2048), decodedPixelSize(result.bytes))
    }
    @Test
    fun webpIsRefusedWithTheFormatReason() = runTest {
        val processor = createWeftImageProcessor()

        val failure = assertFailsWith<WeftMediaException> {
            processor.process(
                bytes = byteArrayOf(1, 2, 3),
                transform = WeftImageTransform(format = WeftImageFormat.WebP),
            )
        }

        assertEquals(WeftMediaFailureReason.UnsupportedFormat, failure.reason)
    }

    @Test
    fun emptyBytesAreRefusedBeforeDecoding() = runTest {
        val processor = createWeftImageProcessor()

        val failure = assertFailsWith<WeftMediaException> {
            processor.process(bytes = ByteArray(0), transform = WeftImageTransform())
        }

        assertEquals(WeftMediaFailureReason.CouldNotDecode, failure.reason)
    }

    /** The pixel size of the image [bytes] decode to, which is what the app will display. */
    private fun decodedPixelSize(bytes: ByteArray): WeftImageSize {
        val image = UIImage(data = bytes.toWeftNSData())
        val scale = image.scale
        return image.size.useContents {
            WeftImageSize(
                width = (this.width * scale).toInt(),
                height = (this.height * scale).toInt(),
            )
        }
    }

    /** Draws a solid JPEG of [width]x[height] pixels, so the test owns its input. */
    private fun jpegBytes(width: Int, height: Int): ByteArray {
        val size = CGSizeMake(width.toDouble(), height.toDouble())
        val format = UIGraphicsImageRendererFormat().apply { scale = 1.0 }
        val image = UIGraphicsImageRenderer(size = size, format = format).imageWithActions {
            UIRectFill(CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()))
        }
        return UIImageJPEGRepresentation(image, 0.9)?.toWeftByteArray()
            ?: error("UIKit could not encode the test image.")
    }
}
