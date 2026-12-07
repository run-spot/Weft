package run.thespot.weft.billing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlin.time.TimeSource

/**
 * Opens a hosted checkout page for one product.
 *
 * Desktop and Web builds have no App Store or Play store, so a purchase there is a browser payment:
 * the app's server creates the payment session and hands this provider a URL, the bridge opens it,
 * and the app's server verifies the result. Weft ships the bridge, the session lifecycle, callback
 * parsing, and polling contract; it never creates a payment or holds a vendor secret.
 *
 * A vendor adapter is a [HostedCheckoutProvider] with the URL builder and callback fields the
 * vendor uses; see [CheckoutCallbackFields] for the fields Toss Payments, PortOne, Stripe, and
 * Lemon Squeezy send back.
 */
public fun interface WebCheckoutProvider {
    /** Creates one checkout session. The browser opens when the caller awaits its result. */
    public fun createSession(request: WebCheckoutRequest): WebCheckoutSession
}

/**
 * One hosted checkout request.
 *
 * @param product the product being bought.
 * @param appAccountToken the app's account token, passed to the URL builder so the server can
 *   attribute the payment.
 * @param correlationId the value this session expects back in its callback or verification; the app
 *   generates it (an order id) and its server keeps the mapping.
 * @param returnUrl where the checkout returns the browser, when the URL builder needs it.
 * @param metadata additional values the URL builder may add to the checkout.
 */
public data class WebCheckoutRequest(
    public val product: PurchaseProduct,
    public val appAccountToken: String? = null,
    public val correlationId: String? = null,
    public val returnUrl: String? = null,
    public val metadata: Map<String, String> = emptyMap(),
)

/** The outcome of one hosted checkout. */
public sealed interface WebCheckoutResult {
    /** The payment completed; [transactionId] is the vendor's payment id for server verification. */
    public data class Completed(
        public val transactionId: String,
        public val purchaseToken: String? = null,
        public val productId: String? = null,
        public val payload: String? = null,
    ) : WebCheckoutResult {
        init {
            require(transactionId.isNotBlank()) { "transactionId must not be blank" }
        }
    }

    /** The browser returned without a final result; the app's server may still confirm it. */
    public data object Pending : WebCheckoutResult

    /** The user abandoned the checkout. */
    public data object Cancelled : WebCheckoutResult

    /** The checkout failed, was declined, or could not be opened. */
    public data class Failed(
        public val reason: PurchaseFailureReason,
        public val message: String? = null,
    ) : WebCheckoutResult
}

/**
 * One checkout in flight.
 *
 * [awaitResult] opens the checkout on its first call and returns when the bridge reports a
 * matching callback, the app's [WebCheckoutVerifier] confirms the payment, the user cancels, or the
 * timeout passes. It never throws for an expected outcome; a transport problem is
 * [WebCheckoutResult.Failed].
 */
public interface WebCheckoutSession {
    /** The URL the bridge opens. The module never logs or stores it. */
    public val checkoutUrl: String

    /** The correlation id the session matches callbacks against, when the request had one. */
    public val correlationId: String?

    /** Opens the checkout if needed and waits for its outcome. */
    public suspend fun awaitResult(): WebCheckoutResult

    /** Stops waiting and reports [WebCheckoutResult.Cancelled]. The browser tab is the user's. */
    public fun cancel()
}

/** A checkout callback the platform bridge received (a deep link, a popup message, or a redirect). */
public data class ExternalCheckoutCallback(
    public val status: ExternalCheckoutStatus,
    public val checkoutId: String? = null,
    public val productId: String? = null,
    public val transactionId: String? = null,
    public val purchaseToken: String? = null,
    public val message: String? = null,
    public val payload: String? = null,
)

/** What a checkout callback says happened. */
public enum class ExternalCheckoutStatus {
    /** The vendor reports a paid checkout. */
    Completed,

    /** The user abandoned the checkout. */
    Cancelled,

    /** The checkout is still processing. */
    Pending,

    /** The checkout failed or the vendor reported an error. */
    Failed,
}

/**
 * The platform's way to open an external checkout and to hear about its return.
 *
 * Desktop opens the system browser, Android starts an `Intent`, iOS opens a URL, and Web opens a
 * popup or a tab. The app's deep-link or popup handler turns the returned URL into an
 * [ExternalCheckoutCallback] with [CheckoutCallbackFields] and passes it to [deliverCallback].
 *
 * The bridge carries no payment state: a callback only tells a waiting session what the vendor
 * reported, and the app's server still verifies the payment before granting anything.
 */
public interface ExternalCheckoutBridge {
    /**
     * Opens [url] in the platform browser. Returns `false` when the platform could not open it,
     * which a session reports as [WebCheckoutResult.Failed] with
     * [PurchaseFailureReason.NotConfigured].
     */
    public suspend fun open(url: String): Boolean

    /** Callbacks delivered to this bridge, for every checkout it opened. */
    public val callbacks: Flow<ExternalCheckoutCallback>

    /** Hands one callback to the bridge, typically from the app's deep-link handler. */
    public fun deliverCallback(callback: ExternalCheckoutCallback)

    /** A bridge that opens nothing and hears nothing; the default on a runtime without one. */
    public companion object {
        /** A bridge that reports every checkout as unsupported. */
        public val None: ExternalCheckoutBridge = object : ExternalCheckoutBridge {
            override suspend fun open(url: String): Boolean = false

            override val callbacks: Flow<ExternalCheckoutCallback> = emptyFlow()

            override fun deliverCallback(callback: ExternalCheckoutCallback) = Unit
        }
    }
}

/**
 * The platform bridge this runtime provides.
 *
 * Desktop opens the system browser through `java.awt.Desktop`, Android starts an `ACTION_VIEW`
 * intent, iOS opens the URL through `UIApplication`, and Web opens a popup and listens for a
 * `postMessage` result. A runtime with no usable mechanism returns [ExternalCheckoutBridge.None],
 * so a checkout reports [PurchaseFailureReason.NotConfigured] instead of pretending to open.
 */
public expect fun defaultExternalCheckoutBridge(): ExternalCheckoutBridge

/**
 * The app's server check for a hosted payment.
 *
 * The browser cannot be trusted to report a paid order, so an app supplies a verifier that asks its
 * own backend (which calls the vendor) whether [request] was paid. A session polls it while the
 * checkout is open. Return [WebCheckoutResult.Pending] to keep polling.
 */
public fun interface WebCheckoutVerifier {
    /** Returns the server's current answer for [request]. */
    public suspend fun verify(request: WebCheckoutRequest): WebCheckoutResult
}

/**
 * A [WebCheckoutProvider] over an [ExternalCheckoutBridge] and an app-backed verifier.
 *
 * ```kotlin
 * val provider = HostedCheckoutProvider(
 *     bridge = defaultExternalCheckoutBridge(),
 *     checkoutUrl = { request -> "https://api.example.com/checkout?order=${request.correlationId}" },
 *     verifier = { request -> api.paymentStatus(request.correlationId!!) },
 * )
 * ```
 *
 * The session opens the URL once, then completes on whichever comes first: a bridge callback that
 * matches this session, a verifier answer that is final, or [timeoutMillis].
 *
 * @param bridge the platform opener and callback source.
 * @param checkoutUrl builds the payment URL from the request; the app's server owns this URL.
 * @param verifier the app's server check, or `null` to rely on callbacks only.
 * @param pollIntervalMillis how often a verifier is asked while the checkout is open.
 * @param timeoutMillis how long a session waits before reporting [WebCheckoutResult.Pending].
 */
public class HostedCheckoutProvider(
    private val bridge: ExternalCheckoutBridge,
    private val checkoutUrl: (WebCheckoutRequest) -> String,
    private val verifier: WebCheckoutVerifier? = null,
    private val pollIntervalMillis: Long = 2_000L,
    private val timeoutMillis: Long = 15L * 60L * 1_000L,
) : WebCheckoutProvider {
    init {
        require(pollIntervalMillis > 0) { "pollIntervalMillis must be positive" }
        require(timeoutMillis > 0) { "timeoutMillis must be positive" }
    }

    override fun createSession(request: WebCheckoutRequest): WebCheckoutSession =
        HostedCheckoutSession(
            request = request,
            checkoutUrl = checkoutUrl(request),
            bridge = bridge,
            verifier = verifier,
            pollIntervalMillis = pollIntervalMillis,
            timeoutMillis = timeoutMillis,
        )
}

@OptIn(ExperimentalCoroutinesApi::class)
private class HostedCheckoutSession(
    private val request: WebCheckoutRequest,
    override val checkoutUrl: String,
    private val bridge: ExternalCheckoutBridge,
    private val verifier: WebCheckoutVerifier?,
    private val pollIntervalMillis: Long,
    private val timeoutMillis: Long,
) : WebCheckoutSession {
    private val opened = CompletableDeferred<Boolean>()
    private val cancellation = CompletableDeferred<Unit>()

    override val correlationId: String?
        get() = request.correlationId

    override suspend fun awaitResult(): WebCheckoutResult {
        if (!opened.isCompleted) {
            opened.complete(bridge.open(checkoutUrl))
        }
        if (!opened.await()) {
            return WebCheckoutResult.Failed(
                reason = PurchaseFailureReason.NotConfigured,
                message = "The platform could not open the checkout in a browser.",
            )
        }

        return coroutineScope {
            val settled = CompletableDeferred<WebCheckoutResult>()

            val callbackJob = launch {
                bridge.callbacks.collect { callback ->
                    if (matches(callback)) settled.complete(callback.toResult())
                }
            }
            val pollJob = verifier?.let { check ->
                launch {
                    val started = TimeSource.Monotonic.markNow()
                    while (!settled.isCompleted && started.elapsedNow().inWholeMilliseconds < timeoutMillis) {
                        val result = try {
                            check.verify(request)
                        } catch (cause: Throwable) {
                            WebCheckoutResult.Failed(
                                reason = PurchaseFailureReason.Network,
                                message = "The payment status check failed.",
                            )
                        }
                        if (result !is WebCheckoutResult.Pending) {
                            settled.complete(result)
                            break
                        }
                        delay(pollIntervalMillis)
                    }
                }
            }

            val winner = select<WebCheckoutResult?> {
                settled.onAwait { it }
                cancellation.onAwait { WebCheckoutResult.Cancelled }
                onTimeout(timeoutMillis) { null }
            }
            callbackJob.cancel()
            pollJob?.cancel()
            winner ?: WebCheckoutResult.Pending
        }
    }

    override fun cancel() {
        cancellation.complete(Unit)
    }

    private fun matches(callback: ExternalCheckoutCallback): Boolean {
        val expected = request.correlationId
        if (expected != null && callback.checkoutId != null) return expected == callback.checkoutId
        val productId = callback.productId
        if (productId != null) return productId == request.product.id
        // A bridge that reports neither a checkout nor a product only has one checkout to speak
        // about, so the session accepts it rather than dropping a real result.
        return expected == null || callback.checkoutId == null
    }

    private fun ExternalCheckoutCallback.toResult(): WebCheckoutResult = when (status) {
        ExternalCheckoutStatus.Completed -> {
            val id = transactionId ?: purchaseToken ?: checkoutId
            if (id == null) {
                WebCheckoutResult.Failed(
                    reason = PurchaseFailureReason.VerificationFailed,
                    message = "The checkout reported success without a transaction id.",
                )
            } else {
                WebCheckoutResult.Completed(
                    transactionId = id,
                    purchaseToken = purchaseToken,
                    productId = productId ?: request.product.id,
                    payload = payload,
                )
            }
        }
        ExternalCheckoutStatus.Cancelled -> WebCheckoutResult.Cancelled
        ExternalCheckoutStatus.Pending -> WebCheckoutResult.Pending
        ExternalCheckoutStatus.Failed -> WebCheckoutResult.Failed(
            reason = PurchaseFailureReason.PaymentDeclined,
            message = message ?: "The checkout did not complete.",
        )
    }
}

/**
 * The query parameter names one vendor uses when it returns to the app.
 *
 * A vendor adapter is this record plus a URL builder; the session, polling, and models stay shared.
 * A field left `null` is not read.
 *
 * @param status the parameter that says paid, cancelled, pending, or failed.
 * @param checkoutId the parameter carrying the app's own correlation id.
 * @param productId the parameter carrying the product id.
 * @param transactionId the parameter carrying the vendor payment id.
 * @param purchaseToken the parameter carrying a token the app's server redeems.
 * @param message the parameter carrying a failure description.
 */
public data class CheckoutCallbackFields(
    public val status: String? = "status",
    public val checkoutId: String? = null,
    public val productId: String? = "product_id",
    public val transactionId: String? = null,
    public val purchaseToken: String? = null,
    public val message: String? = "message",
)

/**
 * The callback fields the four hosted-checkout vendors Weft documents send back.
 *
 * They are field names only: the URL builder, the server-side payment creation, and webhook
 * verification stay in the app and its backend, because a vendor secret must never ship in a client
 * artifact.
 */
public object CheckoutVendors {
    /** Toss Payments: `orderId`, `paymentKey`, `status`. */
    public val TossPayments: CheckoutCallbackFields = CheckoutCallbackFields(
        checkoutId = "orderId",
        transactionId = "paymentKey",
        purchaseToken = "paymentKey",
    )

    /** PortOne: `merchant_uid`, `imp_uid`, `status`. */
    public val PortOne: CheckoutCallbackFields = CheckoutCallbackFields(
        checkoutId = "merchant_uid",
        transactionId = "imp_uid",
    )

    /** Stripe Checkout: `session_id`, `status`. */
    public val Stripe: CheckoutCallbackFields = CheckoutCallbackFields(
        checkoutId = "session_id",
        transactionId = "session_id",
    )

    /** Lemon Squeezy: `order_id`, `status`. */
    public val LemonSqueezy: CheckoutCallbackFields = CheckoutCallbackFields(
        checkoutId = "order_id",
        transactionId = "order_id",
    )
}

/**
 * Reads a checkout return URL into an [ExternalCheckoutCallback].
 *
 * Supports a custom scheme (`weft://checkout?status=paid&orderId=...`) and an `https` return URL.
 * Unknown or missing values become `null`; a missing status with a payment id reads as
 * [ExternalCheckoutStatus.Completed], which is the shape most vendors send on success.
 */
public fun parseCheckoutCallback(
    url: String,
    fields: CheckoutCallbackFields = CheckoutCallbackFields(),
): ExternalCheckoutCallback {
    val query = url.substringAfter('?', missingDelimiterValue = "")
        .substringBefore('#')
    val parameters = buildMap {
        query.split('&')
            .filter { it.isNotBlank() }
            .forEach { pair ->
                val name = decodeUrlComponent(pair.substringBefore('='))
                val value = decodeUrlComponent(pair.substringAfter('=', missingDelimiterValue = ""))
                if (name.isNotEmpty()) put(name, value)
            }
    }

    fun read(name: String?): String? =
        name?.let { parameters[it] }?.takeIf { it.isNotBlank() }

    val statusValue = read(fields.status)?.lowercase()
    val transactionId = read(fields.transactionId)
    val status = when (statusValue) {
        null -> if (transactionId != null) {
            ExternalCheckoutStatus.Completed
        } else {
            ExternalCheckoutStatus.Pending
        }
        "success", "succeeded", "paid", "completed", "complete", "authorized" ->
            ExternalCheckoutStatus.Completed
        "cancel", "cancelled", "canceled", "aborted" -> ExternalCheckoutStatus.Cancelled
        "pending", "processing", "in_progress", "waiting" -> ExternalCheckoutStatus.Pending
        else -> ExternalCheckoutStatus.Failed
    }

    return ExternalCheckoutCallback(
        status = status,
        checkoutId = read(fields.checkoutId),
        productId = read(fields.productId),
        transactionId = transactionId,
        purchaseToken = read(fields.purchaseToken),
        message = read(fields.message),
        payload = null,
    )
}

private fun decodeUrlComponent(value: String): String {
    if ('%' !in value && '+' !in value) return value
    val bytes = mutableListOf<Byte>()
    var index = 0
    while (index < value.length) {
        val character = value[index]
        when {
            character == '+' -> bytes += ' '.code.toByte()
            character == '%' && index + 2 < value.length -> {
                val hex = value.substring(index + 1, index + 3)
                val decoded = hex.toIntOrNull(16)
                if (decoded == null) {
                    bytes += character.code.toByte()
                } else {
                    bytes += decoded.toByte()
                    index += 2
                }
            }
            else -> bytes += character.code.toByte()
        }
        index += 1
    }
    return bytes.toByteArray().decodeToString()
}

/**
 * The [PurchaseStore] a Desktop or Web build uses when it has a hosted checkout.
 *
 * The catalog is app-supplied because a hosted checkout has no store catalog to query. A completed
 * checkout becomes a [Purchase] with [BillingStoreKind.WebCheckout]; entitlements live in the app's
 * backend, and this store remembers what it saw in this process so [queryPurchases] can reconcile a
 * screen without a network round trip.
 */
public class WebCheckoutPurchaseStore(
    catalog: List<PurchaseProduct>,
    private val provider: WebCheckoutProvider,
    private val appAccountToken: String? = null,
    private val nowMillis: () -> Long = { 0L },
    private val correlationId: (PurchaseProduct) -> String = { "weft-checkout-${it.id}" },
) : PurchaseStore {
    private val catalog: List<PurchaseProduct> = catalog.toList()
    private val completed = mutableListOf<Purchase>()

    override val kind: BillingStoreKind
        get() = BillingStoreKind.WebCheckout

    override suspend fun queryProducts(productIds: List<String>): List<PurchaseProduct> {
        val requested = productIds.toSet()
        return catalog.filter { it.id in requested }
    }

    override suspend fun purchase(
        product: PurchaseProduct,
        appAccountToken: String?,
    ): PurchaseResult {
        val request = WebCheckoutRequest(
            product = product,
            appAccountToken = appAccountToken ?: this.appAccountToken,
            correlationId = newCorrelationId(product),
        )
        val result = provider.createSession(request).awaitResult()
        return when (result) {
            is WebCheckoutResult.Completed -> {
                val purchase = Purchase(
                    productId = result.productId ?: product.id,
                    transactionId = result.transactionId,
                    purchaseToken = result.purchaseToken,
                    purchasedAtMillis = nowMillis(),
                    appAccountToken = request.appAccountToken,
                    store = BillingStoreKind.WebCheckout,
                )
                completed += purchase
                PurchaseResult.Completed(purchase)
            }
            WebCheckoutResult.Cancelled -> PurchaseResult.Cancelled
            WebCheckoutResult.Pending -> PurchaseResult.Pending
            is WebCheckoutResult.Failed -> PurchaseResult.Failed(
                PurchaseException(
                    reason = result.reason,
                    message = result.message ?: "The hosted checkout did not complete.",
                ),
            )
        }
    }

    private fun newCorrelationId(product: PurchaseProduct): String = correlationId(product)

    override suspend fun queryPurchases(): List<Purchase> = completed.toList()

    override suspend fun complete(purchase: Purchase) {
        completed.removeAll { it.transactionId == purchase.transactionId }
    }

    override fun close(): Unit = Unit
}
