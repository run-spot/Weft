package run.thespot.weft.media

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Pins how a picker's per-item answers become one outcome.
 *
 * The iOS picker asks `NSItemProvider` for every selected item separately, and the session sat in
 * `Processing` forever when one provider never called back (`MEDIA-IOS-02`). These cases drive the
 * collector the launcher now uses: whatever arrives completes the set, a timeout ends it with the
 * payloads that did arrive, and an answer that comes after either outcome is dropped. The iOS
 * launcher adds the lock and the 30-second timer the platform needs; those two are the only parts
 * a device run covers.
 */
class WeftPickerPayloadCollectorTest {
    private val first = byteArrayOf(1)
    private val second = byteArrayOf(2)
    private val third = byteArrayOf(3)

    @Test
    fun everyItemAnsweringCompletesTheSetOnce() {
        val collector = WeftPickerPayloadCollector(expected = 3)

        assertNull(collector.deliver(0, first))
        assertNull(collector.deliver(1, second))
        val ready = collector.deliver(2, third)

        val payloads = ready ?: error("the last answer must complete the set")
        assertEquals(3, payloads.payloads.size)
        assertSame(first, payloads.payloads[0])
        assertSame(second, payloads.payloads[1])
        assertSame(third, payloads.payloads[2])
        assertFalse(payloads.timedOut)
    }

    @Test
    fun anAnswerAfterTheSetCompletedIsIgnored() {
        val collector = WeftPickerPayloadCollector(expected = 2)
        collector.deliver(0, first)
        collector.deliver(1, second)

        assertNull(collector.deliver(1, third))
        assertNull(collector.deliver(0, third))
        assertNull(collector.expire())
    }

    @Test
    fun theTimeoutFinishesWithThePayloadsThatArrived() {
        val collector = WeftPickerPayloadCollector(expected = 3)
        collector.deliver(0, first)

        val payloads = collector.expire() ?: error("the first expiry must finish the set")

        assertEquals(3, payloads.payloads.size)
        assertSame(first, payloads.payloads[0])
        assertNull(payloads.payloads[1])
        assertNull(payloads.payloads[2])
        assertTrue(payloads.timedOut)
    }

    @Test
    fun theTimeoutAfterACompleteSetDoesNothing() {
        val collector = WeftPickerPayloadCollector(expected = 1)
        collector.deliver(0, first)

        assertNull(collector.expire())
    }

    @Test
    fun theTimeoutExpiresOnlyOnce() {
        val collector = WeftPickerPayloadCollector(expected = 2)
        collector.expire()

        assertNull(collector.expire())
    }

    @Test
    fun anItemThatReportsAnErrorCountsAsAnswered() {
        val collector = WeftPickerPayloadCollector(expected = 2)
        collector.deliver(0, first)

        val payloads = collector.deliver(1, bytes = null) ?: error("a failed item still answers")

        assertSame(first, payloads.payloads[0])
        assertNull(payloads.payloads[1])
        assertFalse(payloads.timedOut)
    }

    @Test
    fun aSecondAnswerForOneItemDoesNotCountTwice() {
        val collector = WeftPickerPayloadCollector(expected = 2)
        assertNull(collector.deliver(0, first))

        assertNull(collector.deliver(0, second))

        val payloads = collector.deliver(1, third) ?: error("both items must answer")
        assertSame(first, payloads.payloads[0])
        assertSame(third, payloads.payloads[1])
    }

    @Test
    fun anIndexOutsideTheSelectionIsIgnored() {
        val collector = WeftPickerPayloadCollector(expected = 1)

        assertNull(collector.deliver(1, first))
        assertNull(collector.deliver(-1, first))

        val payloads = collector.deliver(0, second) ?: error("index 0 is the only item")
        assertSame(second, payloads.payloads[0])
    }

    @Test
    fun anEmptySelectionIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            WeftPickerPayloadCollector(expected = 0)
        }
    }
}
