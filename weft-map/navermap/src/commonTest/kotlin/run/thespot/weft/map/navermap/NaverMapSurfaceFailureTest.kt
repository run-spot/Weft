package run.thespot.weft.map.navermap

import kotlin.test.Test
import kotlin.test.assertEquals

class NaverMapSurfaceFailureTest {
    @Test
    fun failureDetailIncludesTheCauseChainAndSuppressedRollbacks() {
        val rootCause = IllegalStateException("native surface unavailable")
        val failure = IllegalStateException("map start failed", rootCause)
        failure.addSuppressed(IllegalArgumentException("marker restore failed"))

        assertEquals(
            "IllegalStateException: map start failed <- " +
                "IllegalStateException: native surface unavailable (1 suppressed)",
            failure.surfaceFailureDetail(),
        )
    }

    @Test
    fun failureDetailBoundsTheCauseChain() {
        val failure = IllegalStateException(
            "first",
            IllegalStateException(
                "second",
                IllegalStateException("third", IllegalStateException("fourth")),
            ),
        )

        assertEquals(3, failure.surfaceFailureDetail().split(" <- ").size)
    }

    @Test
    fun failureDetailStopsAtACauseCycle() {
        val first = CyclicFailure("first")
        val second = CyclicFailure("second")
        first.nextCause = second
        second.nextCause = first

        assertEquals(
            "CyclicFailure: first <- CyclicFailure: second",
            first.surfaceFailureDetail(maxCauses = 5),
        )
    }

    @Test
    fun failureDetailNamesTheTypeWhenTheMessageIsBlank() {
        assertEquals("IllegalStateException", IllegalStateException().surfaceFailureDetail())
    }
}

private class CyclicFailure(message: String) : Throwable(message) {
    var nextCause: Throwable? = null

    override val cause: Throwable?
        get() = nextCause
}
