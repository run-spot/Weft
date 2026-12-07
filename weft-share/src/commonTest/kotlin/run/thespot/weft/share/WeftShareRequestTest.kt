package run.thespot.weft.share

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeftShareRequestTest {
    @Test
    fun aFileComparesByContent() {
        val first = WeftShareFile("a.txt", "text/plain", byteArrayOf(1, 2, 3))
        val second = WeftShareFile("a.txt", "text/plain", byteArrayOf(1, 2, 3))
        val different = WeftShareFile("a.txt", "text/plain", byteArrayOf(1, 2, 4))

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        assertTrue(first != different)
        assertEquals(3, first.sizeBytes)
    }

    @Test
    fun aFileNeedsANameAndAMediaType() {
        assertFailsWith<IllegalArgumentException> {
            WeftShareFile(" ", "text/plain", byteArrayOf(1))
        }
        assertFailsWith<IllegalArgumentException> {
            WeftShareFile("a.txt", "text", byteArrayOf(1))
        }
    }

    @Test
    fun aFileListCannotBeEmpty() {
        assertFailsWith<IllegalArgumentException> {
            WeftShareContent.Files(emptyList())
        }
    }

    @Test
    fun aTextThatIsOnlyWhitespaceIsEmptyContent() {
        val request = WeftShareRequest(WeftShareContent.Text("   "))

        val failure = request.emptyContentFailure()

        assertEquals(WeftShareFailureReason.EmptyContent, failure?.reason)
    }

    @Test
    fun aLinkWithoutAUrlIsEmptyContent() {
        val request = WeftShareRequest(WeftShareContent.Link(""))

        assertEquals(WeftShareFailureReason.EmptyContent, request.emptyContentFailure()?.reason)
    }

    @Test
    fun aZeroByteFileIsEmptyContent() {
        val file = WeftShareFile("a.txt", "text/plain", ByteArray(0))

        assertEquals(
            WeftShareFailureReason.EmptyContent,
            WeftShareRequest(WeftShareContent.File(file)).emptyContentFailure()?.reason,
        )
        assertEquals(
            WeftShareFailureReason.EmptyContent,
            WeftShareRequest(WeftShareContent.Files(listOf(file))).emptyContentFailure()?.reason,
        )
    }

    @Test
    fun shareableContentHasNoFailure() {
        assertNull(
            WeftShareRequest(WeftShareContent.Text("hello")).emptyContentFailure(),
        )
        assertNull(
            WeftShareRequest(WeftShareContent.Link("https://weft.runthespot.com/record/42"))
                .emptyContentFailure(),
        )
        assertNull(
            WeftShareRequest(
                WeftShareContent.File(WeftShareFile("a.txt", "text/plain", byteArrayOf(7))),
            ).emptyContentFailure(),
        )
    }

    @Test
    fun theTotalSizeCountsEveryFile() {
        val first = WeftShareFile("a.bin", "application/octet-stream", ByteArray(10))
        val second = WeftShareFile("b.bin", "application/octet-stream", ByteArray(5))

        assertEquals(15, WeftShareContent.Files(listOf(first, second)).totalSizeBytes())
        assertEquals(0, WeftShareContent.Text("hello").totalSizeBytes())
    }

    @Test
    fun theSessionDeliversOneResultPerRequest() {
        val session = WeftShareSession()
        val received = mutableListOf<WeftShareResult>()
        val token = session.begin()

        session.finish(token, WeftShareResult.Completed, received::add)
        session.finish(token, WeftShareResult.Cancelled, received::add)

        assertEquals(listOf<WeftShareResult>(WeftShareResult.Completed), received)
        assertEquals(WeftShareState.Finished(WeftShareResult.Completed), session.state.value)
    }

    @Test
    fun theSessionIgnoresAnOlderRequestSettlingLate() {
        val session = WeftShareSession()
        val received = mutableListOf<WeftShareResult>()
        val first = session.begin()
        val second = session.begin()

        session.finish(first, WeftShareResult.Cancelled, received::add)
        assertEquals(emptyList<WeftShareResult>(), received)

        session.finish(second, WeftShareResult.HandedOff("pkg/cls"), received::add)
        assertEquals(listOf<WeftShareResult>(WeftShareResult.HandedOff("pkg/cls")), received)
    }

    @Test
    fun aFailureMessageCannotBeBlank() {
        assertFailsWith<IllegalArgumentException> {
            WeftShareFailure(WeftShareFailureReason.Platform, " ")
        }
    }
}
