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
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Pins the iOS processor's platform rules without needing a device.
 *
 * A simulator can run these: the WebP refusal happens before UIKit is asked to decode anything, so
 * the test proves that iOS reports the format it cannot encode instead of writing JPEG bytes under
 * a WebP name, and the resize tests draw their own input so they can measure the pixels they get
 * back.
 *
 * The resize cases guard `MEDIA-IOS-01`: a renderer built without a format carries the device's
 * screen scale, so on a 2x or 3x screen it multiplied the requested rect and wrote two to three
 * times the pixels the app was told about. Every resize case therefore compares the reported size
 * with the pixels the encoded bytes actually decode to, and one case names the device scale
 * outright so a renderer left at that scale fails instead of merely looking inconsistent.
 */
class IosWeftImageProcessorTest {
    @Test
    fun aResizedImageIsEncodedAtTheRequestedPixelSize() = runTest {
        val result = createWeftImageProcessor().process(
            bytes = jpegBytes(width = 4000, height = 3000),
            transform = WeftImageTransform(maxDimensionPx = 2048),
        )

        // The reported size and the encoded pixels have to agree: a renderer format left at the
        // device scale reported 2048x1536 while writing 6144x4608 pixels on a 3x screen.
        assertEncodedAt(WeftImageSize(2048, 1536), result)
        assertEquals(WeftImageSize(4000, 3000), result.sourceSize)
    }

    @Test
    fun theEncodedPixelsAreNotTheDeviceScaleMultipleOfTheTarget() = runTest {
        // The scale a renderer gets when it is built without a format, which is what the processor
        // used to inherit: the device's screen scale on a Retina phone. The renderer hands back the
        // base format class, so the cast is how its scale is read.
        val defaultFormat = UIGraphicsImageRenderer(size = CGSizeMake(1.0, 1.0)).format
            as UIGraphicsImageRendererFormat
        val deviceScale = defaultFormat.scale
        val target = WeftImageSize(2048, 1536)

        val result = createWeftImageProcessor().process(
            bytes = jpegBytes(width = 4000, height = 3000),
            transform = WeftImageTransform(maxDimensionPx = 2048),
        )
        val encoded = decodedPixelSize(result.bytes)
        println(
            "MEDIA-IOS-01: deviceScale=$deviceScale reported=${result.size} " +
                "encoded=$encoded sizeBytes=${result.sizeBytes}",
        )

        assertEquals(target, result.size)
        assertEquals(target, encoded)
        if (deviceScale > 1.0) {
            // This is the exact size the old code wrote: the target in points times the scale the
            // default renderer format carried. The processor has to stay away from it.
            val inflated = WeftImageSize(
                width = (target.width * deviceScale).toInt(),
                height = (target.height * deviceScale).toInt(),
            )
            assertNotEquals(inflated, encoded, "renderer format was left at the device scale")
        }
    }

    @Test
    fun anImageThatAlreadyFitsKeepsItsPixelSize() = runTest {
        val result = createWeftImageProcessor().process(
            bytes = jpegBytes(width = 1024, height = 768),
            transform = WeftImageTransform(maxDimensionPx = 2048),
        )

        assertEncodedAt(WeftImageSize(1024, 768), result)
        assertEquals(WeftImageSize(1024, 768), result.sourceSize)
    }

    @Test
    fun anImageExactlyAtTheTargetKeepsItsPixelsWithoutARedraw() = runTest {
        val result = createWeftImageProcessor().process(
            bytes = jpegBytes(width = 2048, height = 1536),
            transform = WeftImageTransform(maxDimensionPx = 2048),
        )

        assertEncodedAt(WeftImageSize(2048, 1536), result)
    }

    @Test
    fun aSmallTargetKeepsTheAspectRatioInPixels() = runTest {
        val result = createWeftImageProcessor().process(
            bytes = jpegBytes(width = 4000, height = 3000),
            transform = WeftImageTransform(maxDimensionPx = 64),
        )

        assertEncodedAt(WeftImageSize(64, 48), result)
    }

    @Test
    fun aPanoramaIsCappedOnItsLongerSide() = runTest {
        val result = createWeftImageProcessor().process(
            bytes = jpegBytes(width = 6000, height = 1500),
            transform = WeftImageTransform(maxDimensionPx = 2048),
        )

        assertEncodedAt(WeftImageSize(2048, 512), result)
        assertEquals(WeftImageSize(6000, 1500), result.sourceSize)
    }

    @Test
    fun aPngTransformKeepsTheRequestedPixelSize() = runTest {
        val result = createWeftImageProcessor().process(
            bytes = jpegBytes(width = 3000, height = 4000),
            transform = WeftImageTransform(maxDimensionPx = 2048, format = WeftImageFormat.Png),
        )

        assertEncodedAt(WeftImageSize(1536, 2048), result)
        assertEquals(WeftImageFormat.Png.mimeType, result.mimeType)
    }

    @Test
    fun aLosslessTransformIgnoresTheQuality() = runTest {
        val source = jpegBytes(width = 3000, height = 4000)
        val quiet = createWeftImageProcessor().process(
            bytes = source,
            transform = WeftImageTransform(quality = 1, format = WeftImageFormat.Png),
        )
        val loud = createWeftImageProcessor().process(
            bytes = source,
            transform = WeftImageTransform(quality = 100, format = WeftImageFormat.Png),
        )

        assertEncodedAt(WeftImageSize(1536, 2048), quiet)
        assertEncodedAt(WeftImageSize(1536, 2048), loud)
        assertEquals(loud.sizeBytes, quiet.sizeBytes, "PNG ignores the quality setting")
    }

    @Test
    fun webpIsRefusedWithTheFormatReason() = runTest {
        val failure = assertFailsWith<WeftMediaException> {
            createWeftImageProcessor().process(
                bytes = byteArrayOf(1, 2, 3),
                transform = WeftImageTransform(format = WeftImageFormat.WebP),
            )
        }

        assertEquals(WeftMediaFailureReason.UnsupportedFormat, failure.reason)
    }

    @Test
    fun emptyBytesAreRefusedBeforeDecoding() = runTest {
        val failure = assertFailsWith<WeftMediaException> {
            createWeftImageProcessor().process(bytes = ByteArray(0), transform = WeftImageTransform())
        }

        assertEquals(WeftMediaFailureReason.CouldNotDecode, failure.reason)
    }

    /** Asserts the reported size, the MIME type, and the size the encoded bytes decode to. */
    private fun assertEncodedAt(expected: WeftImageSize, result: WeftProcessedImage) {
        assertEquals(expected, result.size)
        assertEquals(expected, decodedPixelSize(result.bytes))
        assertTrue(result.sizeBytes > 0, "the transform wrote no bytes")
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
