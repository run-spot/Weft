package run.thespot.weft.push

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SseEventAccumulatorTest {
    @Test
    fun returnsTheEventWhenABlankLineClosesIt() {
        val accumulator = SseEventAccumulator()

        assertNull(accumulator.append("event: notification"))
        assertNull(accumulator.append("id: 7"))
        assertNull(accumulator.append("""data: {"title":"Hi"}"""))
        assertEquals("""{"title":"Hi"}""", accumulator.append(""))
    }

    @Test
    fun joinsMultipleDataLinesWithNewlines() {
        val accumulator = SseEventAccumulator()

        accumulator.append("data: first")
        accumulator.append("data: second")
        assertEquals("first\nsecond", accumulator.append(""))
    }

    @Test
    fun acceptsDataWithoutASpaceAndWithCarriageReturns() {
        val accumulator = SseEventAccumulator()

        accumulator.append("data:{\"title\":\"A\"}\r")
        assertEquals("{\"title\":\"A\"}", accumulator.append("\r"))
    }

    @Test
    fun ignoresCommentsAndBlankLinesOutsideAnEvent() {
        val accumulator = SseEventAccumulator()

        assertNull(accumulator.append(": keep-alive"))
        assertNull(accumulator.append(""))
        assertNull(accumulator.append("retry: 5000"))
        assertNull(accumulator.append(""))
    }

    @Test
    fun aSecondEventIsIndependentOfTheFirst() {
        val accumulator = SseEventAccumulator()

        accumulator.append("data: one")
        assertEquals("one", accumulator.append(""))
        accumulator.append("data: two")
        assertEquals("two", accumulator.append(""))
    }
}
