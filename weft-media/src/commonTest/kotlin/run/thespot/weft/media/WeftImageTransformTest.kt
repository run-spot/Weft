package run.thespot.weft.media

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeftImageTransformTest {
    @Test
    fun defaultsFit_aPhonePhotoWithinTwoThousandPixels() {
        val transform = WeftImageTransform()

        assertEquals(2048, transform.maxDimensionPx)
        assertEquals(85, transform.quality)
        assertEquals(WeftImageFormat.Jpeg, transform.format)
        assertTrue(transform.isLossy)
    }

    @Test
    fun aWideImageKeepsItsAspectRatio() {
        val transform = WeftImageTransform(maxDimensionPx = 1024)

        assertEquals(WeftImageSize(1024, 576), transform.scaledSizeOf(4000, 2250))
    }

    @Test
    fun aTallImageIsCappedOnItsLongerSide() {
        val transform = WeftImageTransform(maxDimensionPx = 512)

        assertEquals(WeftImageSize(384, 512), transform.scaledSizeOf(1500, 2000))
    }

    @Test
    fun anImageThatAlreadyFitsIsNeverEnlarged() {
        val transform = WeftImageTransform(maxDimensionPx = 2048)

        assertEquals(WeftImageSize(640, 480), transform.scaledSizeOf(640, 480))
    }

    @Test
    fun aSquareImageBecomesTheMaximumSquare() {
        val transform = WeftImageTransform(maxDimensionPx = 300)

        assertEquals(WeftImageSize(300, 300), transform.scaledSizeOf(1200, 1200))
    }

    @Test
    fun aPanoramaKeepsATwoPixelShortSideRatherThanCollapsing() {
        val transform = WeftImageTransform(maxDimensionPx = 100)

        assertEquals(WeftImageSize(100, 1), transform.scaledSizeOf(10_000, 40))
    }

    @Test
    fun anImageAtTheLimitIsNotResized() {
        val transform = WeftImageTransform(maxDimensionPx = 2048)

        assertEquals(WeftImageSize(2048, 1365), transform.scaledSizeOf(2048, 1365))
    }

    @Test
    fun aPngIsLosslessAndIgnoresQuality() {
        val transform = WeftImageTransform(format = WeftImageFormat.Png, quality = 3)

        assertFalse(transform.isLossy)
    }

    @Test
    fun aNonPositiveDimensionIsRejected() {
        val transform = WeftImageTransform()

        assertFailsWith<IllegalArgumentException> { transform.scaledSizeOf(0, 100) }
        assertFailsWith<IllegalArgumentException> { transform.scaledSizeOf(100, -1) }
    }

    @Test
    fun aNonPositiveMaximumIsRejected() {
        assertFailsWith<IllegalArgumentException> { WeftImageTransform(maxDimensionPx = 0) }
    }

    @Test
    fun aQualityOutsideTheRangeIsRejected() {
        assertFailsWith<IllegalArgumentException> { WeftImageTransform(quality = 0) }
        assertFailsWith<IllegalArgumentException> { WeftImageTransform(quality = 101) }
        assertEquals(100, WeftImageTransform(quality = 100).quality)
        assertEquals(1, WeftImageTransform(quality = 1).quality)
    }

    @Test
    fun formatsCarryTheirMimeTypeAndExtension() {
        assertEquals("image/jpeg", WeftImageFormat.Jpeg.mimeType)
        assertEquals("jpg", WeftImageFormat.Jpeg.fileExtension)
        assertEquals("image/png", WeftImageFormat.Png.mimeType)
        assertEquals("png", WeftImageFormat.Png.fileExtension)
        assertEquals("image/webp", WeftImageFormat.WebP.mimeType)
        assertEquals("webp", WeftImageFormat.WebP.fileExtension)
    }

    @Test
    fun anImageSizeReportsItsLongestSide() {
        assertEquals(2000, WeftImageSize(1500, 2000).longestSide)
        assertEquals(1500, WeftImageSize(1500, 1500).longestSide)
        assertFailsWith<IllegalArgumentException> { WeftImageSize(0, 10) }
    }
}
