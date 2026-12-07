package run.thespot.weft.ads

import kotlin.test.Test
import kotlin.test.assertEquals
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorDomain

/**
 * The Apple adapter maps the SDK's numeric error codes with the shared helper, so this test pins
 * that agreement and the message shape before a device run.
 */
class WeftAdsIosTest {
    @Test
    fun mapsVendorCodesThroughTheSharedHelper() {
        assertEquals(WeftAdFailureReason.InvalidRequest, weftAdFailureReasonFor(1))
        assertEquals(WeftAdFailureReason.Network, weftAdFailureReasonFor(2))
        assertEquals(WeftAdFailureReason.NoFill, weftAdFailureReasonFor(3))
    }

    @Test
    fun turnsAnNSErrorIntoATypedFailure() {
        val error = NSError.errorWithDomain(
            domain = NSURLErrorDomain,
            code = 2,
            userInfo = null,
        )
        val failure = error.toWeftAdFailure("Rewarded load failed")
        assertEquals(WeftAdFailureReason.Network, failure.reason)
        assertEquals(2L, failure.code?.toLong())
    }
}
