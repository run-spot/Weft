package run.thespot.weft.media

import androidx.compose.runtime.mutableStateOf
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Pins how a capture file survives the camera app taking the activity away.
 *
 * Rotation or a return from the camera app rebuilds the composition, so the launcher that receives
 * the answer is a new object while the file was written by the previous one. The path lives in the
 * saved instance state, and these tests drive the state holder both launchers share: the one that
 * comes back after recreation must still find the file and clear it exactly once. Before this
 * holder existed the path lived on the launcher, the rebuilt launcher found nothing, and the answer
 * was reported as a cancellation with the photo left behind in the cache.
 */
class PendingCaptureTest {
    @Test
    fun aRebuiltLauncherFindsTheFileTheFirstOnePut() {
        val state = mutableStateOf<String?>(null)
        val file = File("/tmp/weft-media/capture-1.jpg")
        PendingCapture(state).put(file)

        // `rememberSaveable` restores the saved path into a fresh state object, not the old one.
        val restored = mutableStateOf(state.value)
        val rebuilt = PendingCapture(restored)

        assertEquals(file, rebuilt.take())
        assertNull(restored.value)
    }

    @Test
    fun noPendingCaptureHasNoFile() {
        val capture = PendingCapture(mutableStateOf(null))

        assertNull(capture.file)
        assertNull(capture.take())
    }

    @Test
    fun takingACaptureClearsItForGood() {
        val capture = PendingCapture(mutableStateOf<String?>(null))
        capture.put(File("/tmp/weft-media/capture-2.jpg"))

        assertNotNull(capture.take())
        assertNull(capture.take())
        assertNull(capture.file)
    }

    @Test
    fun aSecondCaptureReplacesTheFirst() {
        val capture = PendingCapture(mutableStateOf<String?>(null))
        capture.put(File("/tmp/weft-media/capture-3.jpg"))
        capture.put(File("/tmp/weft-media/capture-4.jpg"))

        assertEquals(File("/tmp/weft-media/capture-4.jpg"), capture.take())
    }
}
