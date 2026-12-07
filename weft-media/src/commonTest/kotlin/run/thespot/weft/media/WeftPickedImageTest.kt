package run.thespot.weft.media

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class WeftPickedImageTest {
    private fun image(
        id: String = "content://photo/1",
        bytes: ByteArray = byteArrayOf(1, 2, 3),
        fileName: String? = "photo.jpg",
    ): WeftPickedImage = WeftPickedImage(
        id = id,
        source = WeftMediaSource.Picker,
        mimeType = WeftImageFormat.Jpeg.mimeType,
        fileName = fileName,
        width = 800,
        height = 600,
        bytes = bytes,
    )

    @Test
    fun twoPicksOfTheSamePhotoAreEqual() {
        assertEquals(image(), image())
        assertEquals(image().hashCode(), image().hashCode())
    }

    @Test
    fun differentBytesAreDifferentMedia() {
        assertNotEquals(image(), image(bytes = byteArrayOf(1, 2, 4)))
    }

    @Test
    fun theDescriptionReportsTheRealSize() {
        val picked = image(bytes = ByteArray(2048))

        assertEquals(2048L, picked.sizeBytes)
        assertEquals(WeftImageSize(800, 600), picked.size)
        assertTrue(picked.toString().contains("sizeBytes=2048"))
    }

    @Test
    fun anEmptyImageIsRejected() {
        assertFailsWith<IllegalArgumentException> { image(bytes = ByteArray(0)) }
    }

    @Test
    fun aBlankIdentifierIsRejected() {
        assertFailsWith<IllegalArgumentException> { image(id = " ") }
    }

    @Test
    fun aNameTakesTheExtensionOfTheEncodedFormat() {
        assertEquals("IMG_0001.jpg", weftMediaFileName("IMG_0001.HEIC", "image/jpeg", "picked-1"))
        assertEquals("IMG_0001.png", weftMediaFileName("IMG_0001.HEIC", "image/png", "picked-1"))
        assertEquals("IMG_0001.webp", weftMediaFileName("IMG_0001", "image/webp", "picked-1"))
        assertEquals("picked-1.jpg", weftMediaFileName(null, "image/jpeg", "picked-1"))
        assertEquals("picked-1.jpg", weftMediaFileName(".hidden", "image/jpeg", "picked-1"))
        assertEquals("picked-1.jpg", weftMediaFileName("   ", "image/jpeg", "picked-1"))
    }

    @Test
    fun anUnknownMimeTypeFallsBackToJpeg() {
        assertEquals("jpg", weftMediaExtensionFor("image/heic"))
        assertEquals("jpg", weftMediaExtensionFor(""))
        assertEquals("png", weftMediaExtensionFor("IMAGE/PNG"))
    }

    @Test
    fun anUnsupportedProcessorFailsLoudlyInsteadOfReturningTheInput() = runTest {
        val processor = UnsupportedWeftImageProcessor()

        val failure = assertFailsWith<WeftMediaException> {
            processor.process(byteArrayOf(1, 2, 3), WeftImageTransform())
        }

        assertEquals(WeftMediaFailureReason.Unsupported, failure.reason)
    }
}
