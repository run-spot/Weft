@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.media

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Pins the iOS processor's platform rule without needing a decoded image.
 *
 * A simulator can run this: the WebP refusal happens before UIKit is asked to decode anything, so
 * the test proves that iOS reports the format it cannot encode instead of writing JPEG bytes under
 * a WebP name.
 */
class IosWeftImageProcessorTest {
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
}
