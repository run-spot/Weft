package run.thespot.weft.media

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DesktopWeftImageProcessorTest {
    private val processor: WeftImageProcessor = createWeftImageProcessor()

    private fun encode(width: Int, height: Int, format: String = "png"): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until width) {
            for (y in 0 until height) {
                image.setRGB(x, y, if ((x + y) % 2 == 0) Color.ORANGE.rgb else Color.BLUE.rgb)
            }
        }
        val output = ByteArrayOutputStream()
        check(ImageIO.write(image, format, output)) { "ImageIO has no $format writer" }
        return output.toByteArray()
    }

    private fun decode(bytes: ByteArray): BufferedImage =
        ImageIO.read(ByteArrayInputStream(bytes)) ?: error("the result is not an image")

    @Test
    fun aLargeImageIsScaledToTheRequestedLongestSide() = runTest {
        val processed = processor.process(
            bytes = encode(400, 200),
            transform = WeftImageTransform(maxDimensionPx = 100),
        )

        assertEquals(WeftImageSize(100, 50), processed.size)
        assertEquals(WeftImageSize(400, 200), processed.sourceSize)
        assertTrue(processed.wasResized)
        assertEquals("image/jpeg", processed.mimeType)
        assertEquals(100, decode(processed.bytes).width)
        assertEquals(50, decode(processed.bytes).height)
    }

    @Test
    fun anImageThatAlreadyFitsKeepsItsSize() = runTest {
        val processed = processor.process(
            bytes = encode(120, 80),
            transform = WeftImageTransform(maxDimensionPx = 512),
        )

        assertEquals(WeftImageSize(120, 80), processed.size)
        assertTrue(!processed.wasResized)
    }

    @Test
    fun aPngRequestWritesLosslessPng() = runTest {
        val processed = processor.process(
            bytes = encode(300, 300),
            transform = WeftImageTransform(
                maxDimensionPx = 150,
                format = WeftImageFormat.Png,
            ),
        )

        assertEquals("image/png", processed.mimeType)
        assertEquals(WeftImageSize(150, 150), processed.size)
        assertEquals(WeftImageSize(150, 150), decode(processed.bytes).let {
            WeftImageSize(it.width, it.height)
        })
    }

    @Test
    fun aJpegResultCarriesTheJpegSignature() = runTest {
        val processed = processor.process(encode(64, 64), WeftImageTransform())

        assertEquals(0xFF.toByte(), processed.bytes[0])
        assertEquals(0xD8.toByte(), processed.bytes[1])
    }

    @Test
    fun aTransparentSourceIsFlattenedForJpeg() = runTest {
        val image = BufferedImage(80, 40, BufferedImage.TYPE_INT_ARGB)
        val output = ByteArrayOutputStream()
        check(ImageIO.write(image, "png", output))

        val processed = processor.process(output.toByteArray(), WeftImageTransform())

        assertEquals(WeftImageSize(80, 40), processed.size)
        assertEquals("image/jpeg", processed.mimeType)
    }

    @Test
    fun webpIsRefusedWithTheFormatReason() = runTest {
        val failure = assertFailsWith<WeftMediaException> {
            processor.process(
                bytes = encode(64, 64),
                transform = WeftImageTransform(format = WeftImageFormat.WebP),
            )
        }

        assertEquals(WeftMediaFailureReason.UnsupportedFormat, failure.reason)
    }

    @Test
    fun bytesThatAreNotAnImageAreRefused() = runTest {
        val failure = assertFailsWith<WeftMediaException> {
            processor.process(byteArrayOf(0, 1, 2, 3), WeftImageTransform())
        }

        assertEquals(WeftMediaFailureReason.CouldNotDecode, failure.reason)
    }

    @Test
    fun theQualitySettingChangesTheEncodedSize() = runTest {
        val source = encode(600, 400)

        val low = processor.process(source, WeftImageTransform(quality = 10))
        val high = processor.process(source, WeftImageTransform(quality = 95))

        check(low.sizeBytes < high.sizeBytes) {
            "expected quality 10 (${low.sizeBytes} bytes) to be smaller than quality 95 " +
                "(${high.sizeBytes} bytes)"
        }
    }
}
