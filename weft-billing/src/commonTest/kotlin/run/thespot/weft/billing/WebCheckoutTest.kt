@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package run.thespot.weft.billing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

private val pass = PurchaseProduct(
    id = "pro.year",
    title = "One-year pass",
    description = "Unlocks every feature for one year.",
    priceLabel = "₩12,000",
    currencyCode = "KRW",
    type = PurchaseProductType.NonConsumable,
)

private class FakeBridge(
    var canOpen: Boolean = true,
) : ExternalCheckoutBridge {
    private val mutable = MutableSharedFlow<ExternalCheckoutCallback>(extraBufferCapacity = 8)
    var openedUrl: String? = null

    override val callbacks: Flow<ExternalCheckoutCallback> = mutable.asSharedFlow()

    override suspend fun open(url: String): Boolean {
        openedUrl = url
        return canOpen
    }

    override fun deliverCallback(callback: ExternalCheckoutCallback) {
        mutable.tryEmit(callback)
    }
}

private class FixedProvider(private val result: WebCheckoutResult) : WebCheckoutProvider {
    var lastRequest: WebCheckoutRequest? = null

    override fun createSession(request: WebCheckoutRequest): WebCheckoutSession {
        lastRequest = request
        return object : WebCheckoutSession {
            override val checkoutUrl: String = "https://pay.test/${request.product.id}"
            override val correlationId: String? = request.correlationId
            override suspend fun awaitResult(): WebCheckoutResult = result
            override fun cancel() = Unit
        }
    }
}

class HostedCheckoutSessionTest {
    @Test
    fun theSessionOpensTheBuiltUrl() = runTest {
        val bridge = FakeBridge()
        val provider = HostedCheckoutProvider(
            bridge = bridge,
            checkoutUrl = { request -> "https://pay.test/${request.product.id}?order=${request.correlationId}" },
            timeoutMillis = 60_000L,
        )
        val session = provider.createSession(WebCheckoutRequest(pass, correlationId = "order-1"))
        val deferred = async { session.awaitResult() }
        runCurrent()
        assertEquals("https://pay.test/pro.year?order=order-1", bridge.openedUrl)
        session.cancel()
        assertEquals(WebCheckoutResult.Cancelled, deferred.await())
    }

    @Test
    fun aMatchingCallbackCompletesTheSession() = runTest {
        val bridge = FakeBridge()
        val provider = HostedCheckoutProvider(
            bridge = bridge,
            checkoutUrl = { "https://pay.test/checkout" },
            timeoutMillis = 60_000L,
        )
        val session = provider.createSession(WebCheckoutRequest(pass, correlationId = "order-1"))
        val deferred = async { session.awaitResult() }
        runCurrent()

        bridge.deliverCallback(
            ExternalCheckoutCallback(
                status = ExternalCheckoutStatus.Completed,
                checkoutId = "other-order",
                transactionId = "pay-other",
            ),
        )
        runCurrent()
        assertFalse(deferred.isCompleted)

        bridge.deliverCallback(
            ExternalCheckoutCallback(
                status = ExternalCheckoutStatus.Completed,
                checkoutId = "order-1",
                transactionId = "pay-1",
                purchaseToken = "token-1",
                productId = "pro.year",
            ),
        )
        runCurrent()
        val completed = assertIs<WebCheckoutResult.Completed>(deferred.await())
        assertEquals("pay-1", completed.transactionId)
        assertEquals("token-1", completed.purchaseToken)
    }

    @Test
    fun aCallbackWithoutACheckoutIdMatchesTheProduct() = runTest {
        val bridge = FakeBridge()
        val provider = HostedCheckoutProvider(
            bridge = bridge,
            checkoutUrl = { "https://pay.test/checkout" },
            timeoutMillis = 60_000L,
        )
        val session = provider.createSession(WebCheckoutRequest(pass, correlationId = "order-1"))
        val deferred = async { session.awaitResult() }
        runCurrent()

        bridge.deliverCallback(
            ExternalCheckoutCallback(
                status = ExternalCheckoutStatus.Completed,
                productId = "pro.year",
                transactionId = "pay-2",
            ),
        )
        runCurrent()
        val completed = assertIs<WebCheckoutResult.Completed>(deferred.await())
        assertEquals("pay-2", completed.transactionId)
    }

    @Test
    fun anUnopenableCheckoutReportsNotConfigured() = runTest {
        val provider = HostedCheckoutProvider(
            bridge = FakeBridge(canOpen = false),
            checkoutUrl = { "https://pay.test/checkout" },
        )
        val result = provider.createSession(WebCheckoutRequest(pass)).awaitResult()
        val failure = assertIs<WebCheckoutResult.Failed>(result)
        assertEquals(PurchaseFailureReason.NotConfigured, failure.reason)
    }

    @Test
    fun aSessionWithoutAnAnswerTimesOutAsPending() = runTest {
        val provider = HostedCheckoutProvider(
            bridge = FakeBridge(),
            checkoutUrl = { "https://pay.test/checkout" },
            timeoutMillis = 1_000L,
        )
        val deferred = async { provider.createSession(WebCheckoutRequest(pass)).awaitResult() }
        runCurrent()
        advanceTimeBy(1_500L)
        runCurrent()
        assertEquals(WebCheckoutResult.Pending, deferred.await())
    }

    @Test
    fun aVerifierCanSettleTheSession() = runTest {
        var calls = 0
        val provider = HostedCheckoutProvider(
            bridge = FakeBridge(),
            checkoutUrl = { "https://pay.test/checkout" },
            verifier = {
                calls += 1
                if (calls < 2) {
                    WebCheckoutResult.Pending
                } else {
                    WebCheckoutResult.Completed(transactionId = "server-pay-1")
                }
            },
            pollIntervalMillis = 100L,
            timeoutMillis = 60_000L,
        )
        val deferred = async { provider.createSession(WebCheckoutRequest(pass)).awaitResult() }
        advanceUntilIdle()
        val completed = assertIs<WebCheckoutResult.Completed>(deferred.await())
        assertEquals("server-pay-1", completed.transactionId)
        assertTrue(calls >= 2)
    }

    @Test
    fun aDeclinedCallbackReportsPaymentDeclined() = runTest {
        val bridge = FakeBridge()
        val provider = HostedCheckoutProvider(
            bridge = bridge,
            checkoutUrl = { "https://pay.test/checkout" },
            timeoutMillis = 60_000L,
        )
        val session = provider.createSession(WebCheckoutRequest(pass, correlationId = "order-9"))
        val deferred = async { session.awaitResult() }
        runCurrent()
        bridge.deliverCallback(
            ExternalCheckoutCallback(
                status = ExternalCheckoutStatus.Failed,
                checkoutId = "order-9",
                message = "The card was declined.",
            ),
        )
        runCurrent()
        val failure = assertIs<WebCheckoutResult.Failed>(deferred.await())
        assertEquals(PurchaseFailureReason.PaymentDeclined, failure.reason)
        assertEquals("The card was declined.", failure.message)
    }
}

class CheckoutCallbackParsingTest {
    @Test
    fun tossPaymentsFields() {
        val callback = parseCheckoutCallback(
            "weft://checkout?status=paid&orderId=ord-1&paymentKey=pk-1",
            CheckoutVendors.TossPayments,
        )
        assertEquals(ExternalCheckoutStatus.Completed, callback.status)
        assertEquals("ord-1", callback.checkoutId)
        assertEquals("pk-1", callback.transactionId)
        assertEquals("pk-1", callback.purchaseToken)
    }

    @Test
    fun portOneFields() {
        val callback = parseCheckoutCallback(
            "https://app.test/return?status=cancelled&merchant_uid=m-1&imp_uid=imp-1",
            CheckoutVendors.PortOne,
        )
        assertEquals(ExternalCheckoutStatus.Cancelled, callback.status)
        assertEquals("m-1", callback.checkoutId)
        assertEquals("imp-1", callback.transactionId)
    }

    @Test
    fun stripeFieldsWithoutAStatusReadAsCompleted() {
        val callback = parseCheckoutCallback(
            "https://app.test/return?session_id=cs_test_1",
            CheckoutVendors.Stripe,
        )
        assertEquals(ExternalCheckoutStatus.Completed, callback.status)
        assertEquals("cs_test_1", callback.transactionId)
    }

    @Test
    fun lemonSqueezyFields() {
        val callback = parseCheckoutCallback(
            "https://app.test/return?order_id=ls-1&status=pending",
            CheckoutVendors.LemonSqueezy,
        )
        assertEquals(ExternalCheckoutStatus.Pending, callback.status)
        assertEquals("ls-1", callback.checkoutId)
        assertEquals("ls-1", callback.transactionId)
    }

    @Test
    fun percentEncodedValuesAreDecoded() {
        val callback = parseCheckoutCallback(
            "https://app.test/return?status=paid&product_id=pro.year%20plus&message=Paid+in+full",
            CheckoutCallbackFields(),
        )
        assertEquals("pro.year plus", callback.productId)
        assertEquals("Paid in full", callback.message)
    }

    @Test
    fun anUnknownStatusReadsAsFailed() {
        val callback = parseCheckoutCallback(
            "https://app.test/return?status=expired",
            CheckoutCallbackFields(),
        )
        assertEquals(ExternalCheckoutStatus.Failed, callback.status)
    }
}

class WebCheckoutPurchaseStoreTest {
    @Test
    fun aCompletedCheckoutBecomesAWebPurchase() = runTest {
        val provider = FixedProvider(
            WebCheckoutResult.Completed(
                transactionId = "pay-1",
                purchaseToken = "token-1",
                productId = "pro.year",
            ),
        )
        val store = WebCheckoutPurchaseStore(
            catalog = listOf(pass),
            provider = provider,
            appAccountToken = "account-1",
            nowMillis = { 5_000L },
        )
        val result = store.purchase(pass, appAccountToken = null)
        val completed = assertIs<PurchaseResult.Completed>(result)
        assertEquals(BillingStoreKind.WebCheckout, completed.purchase.store)
        assertEquals("pay-1", completed.purchase.transactionId)
        assertEquals("token-1", completed.purchase.purchaseToken)
        assertEquals(5_000L, completed.purchase.purchasedAtMillis)
        assertEquals("account-1", provider.lastRequest?.appAccountToken)
        assertEquals(1, store.queryPurchases().size)
    }

    @Test
    fun aCancelledCheckoutIsCancelled() = runTest {
        val store = WebCheckoutPurchaseStore(listOf(pass), FixedProvider(WebCheckoutResult.Cancelled))
        assertEquals(PurchaseResult.Cancelled, store.purchase(pass, appAccountToken = null))
    }

    @Test
    fun aPendingCheckoutIsPending() = runTest {
        val store = WebCheckoutPurchaseStore(listOf(pass), FixedProvider(WebCheckoutResult.Pending))
        assertEquals(PurchaseResult.Pending, store.purchase(pass, appAccountToken = null))
    }

    @Test
    fun aFailedCheckoutCarriesItsReason() = runTest {
        val store = WebCheckoutPurchaseStore(
            listOf(pass),
            FixedProvider(
                WebCheckoutResult.Failed(
                    reason = PurchaseFailureReason.Network,
                    message = "The payment server did not answer.",
                ),
            ),
        )
        val result = store.purchase(pass, appAccountToken = null)
        val failure = assertIs<PurchaseResult.Failed>(result)
        assertEquals(PurchaseFailureReason.Network, failure.exception.reason)
        assertEquals("The payment server did not answer.", failure.exception.message)
    }

    @Test
    fun completingACheckoutPurchaseDropsIt() = runTest {
        val store = WebCheckoutPurchaseStore(
            listOf(pass),
            FixedProvider(WebCheckoutResult.Completed(transactionId = "pay-9")),
        )
        val purchase = assertIs<PurchaseResult.Completed>(
            store.purchase(pass, appAccountToken = null),
        ).purchase
        store.complete(purchase)
        assertTrue(store.queryPurchases().isEmpty())
    }
}
