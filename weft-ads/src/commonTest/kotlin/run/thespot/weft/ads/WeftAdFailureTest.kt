package run.thespot.weft.ads

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WeftAdFailureTest {
    @Test
    fun mapsTheSharedVendorCodes() {
        assertEquals(WeftAdFailureReason.PlatformFailure, weftAdFailureReasonFor(0))
        assertEquals(WeftAdFailureReason.InvalidRequest, weftAdFailureReasonFor(1))
        assertEquals(WeftAdFailureReason.Network, weftAdFailureReasonFor(2))
        assertEquals(WeftAdFailureReason.NoFill, weftAdFailureReasonFor(3))
    }

    @Test
    fun mapsUnknownCodesToPlatformFailure() {
        assertEquals(WeftAdFailureReason.PlatformFailure, weftAdFailureReasonFor(99))
        assertEquals(WeftAdFailureReason.PlatformFailure, weftAdFailureReasonFor(-1))
    }

    @Test
    fun rejectsBlankFailureMessage() {
        assertFailsWith<IllegalArgumentException> {
            WeftAdFailure(reason = WeftAdFailureReason.PlatformFailure, message = " ")
        }
    }

    @Test
    fun keepsTheVendorCode() {
        val failure = WeftAdFailure(
            reason = WeftAdFailureReason.NoFill,
            message = "No fill",
            code = 3,
        )
        assertEquals(3, failure.code)
    }
}
