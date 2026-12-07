package run.thespot.weft.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase as PlayPurchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Google Play Billing behind [PurchaseStore].
 *
 * The adapter owns one [BillingClient] connection, resolves products with both Play product types
 * (a store answers only the type a product belongs to), presents the Play purchase sheet with the
 * foreground Activity the app attached, and acknowledges or consumes after delivery.
 *
 * Two Play facts shape the shared contract:
 *
 * - Play does not report a product's consumability, so [typeHints] from the app catalog decide
 *   whether [complete] consumes or acknowledges. An unknown product is acknowledged, which is the
 *   safe choice: consuming a non-consumable would let the same account buy it again.
 * - Play does not report a subscription's expiry in the purchase. `expiresAtMillis` stays `null`
 *   and the app's server, which verifies the purchase token with Google, owns the entitlement end.
 *
 * An app that dismisses the sheet is a [PurchaseResult.Cancelled]; a pending payment method is
 * [PurchaseResult.Pending]; a second purchase of an owned non-consumable is
 * [PurchaseFailureReason.AlreadyOwned] and the screen should call [PurchaseManager.restore].
 */
public class GooglePlayPurchaseStore public constructor(
    context: Context,
    private val activityProvider: () -> Activity? = { null },
    private val typeHints: Map<String, PurchaseProductType> = emptyMap(),
) : PurchaseStore {
    private val appContext: Context = context.applicationContext
    private val connection = Mutex()
    private val purchasing = Mutex()
    private var client: BillingClient? = null
    private var pendingPurchase: CompletableDeferred<PurchaseResult>? = null

    override val kind: BillingStoreKind
        get() = BillingStoreKind.GooglePlay

    private val purchasesUpdatedListener = PurchasesUpdatedListener { result, purchases ->
        val pending = pendingPurchase ?: return@PurchasesUpdatedListener
        when (result.responseCode) {
            BillingResponseCode.OK -> {
                val purchase = purchases?.firstOrNull()
                if (purchase == null) {
                    pending.complete(
                        PurchaseResult.Failed(
                            PurchaseException(
                                reason = PurchaseFailureReason.Unknown,
                                message = "Play reported success without a purchase.",
                            ),
                        ),
                    )
                } else {
                    pending.complete(purchase.toResult())
                }
            }
            BillingResponseCode.USER_CANCELED -> pending.complete(PurchaseResult.Cancelled)
            BillingResponseCode.ITEM_ALREADY_OWNED -> pending.complete(
                PurchaseResult.Failed(
                    PurchaseException(
                        reason = PurchaseFailureReason.AlreadyOwned,
                        message = "This account already owns the product. Call restore().",
                    ),
                ),
            )
            else -> pending.complete(PurchaseResult.Failed(result.toException()))
        }
    }

    override suspend fun queryProducts(productIds: List<String>): List<PurchaseProduct> {
        if (productIds.isEmpty()) return emptyList()
        val billing = connect()
        val inApp = queryDetails(billing, productIds, ProductType.INAPP)
        val subscriptions = queryDetails(billing, productIds, ProductType.SUBS)
        return (inApp + subscriptions).map { it.toPurchaseProduct() }
    }

    override suspend fun purchase(
        product: PurchaseProduct,
        appAccountToken: String?,
    ): PurchaseResult = purchasing.withLock {
        val activity = activityProvider() ?: return@withLock PurchaseResult.Failed(
            PurchaseException(
                reason = PurchaseFailureReason.NotConfigured,
                message = "Google Play needs a foreground Activity. " +
                    "Call attachWeftBillingActivity(activity) while the screen is visible.",
            ),
        )
        val billing = connect()
        val productType = if (product.type == PurchaseProductType.AutoRenewableSubscription) {
            ProductType.SUBS
        } else {
            ProductType.INAPP
        }
        val details = try {
            queryDetails(billing, listOf(product.id), productType).firstOrNull()
        } catch (cause: Throwable) {
            val failure = cause.asPurchaseException()
            return@withLock PurchaseResult.Failed(failure)
        } ?: return@withLock PurchaseResult.Failed(
            PurchaseException(
                reason = PurchaseFailureReason.ProductNotFound,
                message = "Play does not offer '${product.id}' for this account.",
            ),
        )

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (productType == ProductType.SUBS) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken != null) productParams.setOfferToken(offerToken)
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams.build()))
            .apply {
                if (appAccountToken != null) {
                    setObfuscatedAccountId(appAccountToken.take(64))
                }
            }
            .build()

        val deferred = CompletableDeferred<PurchaseResult>()
        pendingPurchase = deferred
        try {
            val launch = withContext(Dispatchers.Main) {
                billing.launchBillingFlow(activity, flowParams)
            }
            if (launch.responseCode != BillingResponseCode.OK) {
                return@withLock PurchaseResult.Failed(launch.toException())
            }
            deferred.await()
        } finally {
            pendingPurchase = null
        }
    }

    override suspend fun queryPurchases(): List<Purchase> {
        val billing = connect()
        val inApp = queryOwnedPurchases(billing, ProductType.INAPP)
        val subscriptions = queryOwnedPurchases(billing, ProductType.SUBS)
        return (inApp + subscriptions)
            .filter { it.purchaseState == PlayPurchase.PurchaseState.PURCHASED }
            .map { it.toPurchase() }
    }

    override suspend fun complete(purchase: Purchase) {
        val token = purchase.purchaseToken ?: throw PurchaseException(
            reason = PurchaseFailureReason.NotConfigured,
            message = "A Play purchase needs its purchase token to complete.",
        )
        val billing = connect()
        if (typeHints[purchase.productId] == PurchaseProductType.Consumable) {
            val params = ConsumeParams.newBuilder().setPurchaseToken(token).build()
            suspendCancellableCoroutine { continuation ->
                billing.consumeAsync(params) { result, _ ->
                    if (result.responseCode == BillingResponseCode.OK) {
                        continuation.resume(Unit)
                    } else {
                        continuation.resumeWithException(result.toException())
                    }
                }
            }
        } else {
            val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()
            suspendCancellableCoroutine { continuation ->
                billing.acknowledgePurchase(params) { result ->
                    if (result.responseCode == BillingResponseCode.OK) {
                        continuation.resume(Unit)
                    } else {
                        continuation.resumeWithException(result.toException())
                    }
                }
            }
        }
    }

    override fun close() {
        client?.endConnection()
        client = null
    }

    private suspend fun connect(): BillingClient = connection.withLock {
        client?.takeIf { it.isReady }?.let { return@withLock it }
        client?.endConnection()
        val created = BillingClient.newBuilder(appContext)
            .setListener(purchasesUpdatedListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
            )
            .build()
        val result = suspendCancellableCoroutine { continuation ->
            created.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (continuation.isActive) continuation.resume(billingResult)
                }

                override fun onBillingServiceDisconnected() = Unit
            })
        }
        if (result.responseCode != BillingResponseCode.OK) {
            created.endConnection()
            throw result.toException()
        }
        client = created
        created
    }

    private suspend fun queryDetails(
        billing: BillingClient,
        productIds: List<String>,
        productType: String,
    ): List<ProductDetails> {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                productIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(productType)
                        .build()
                },
            )
            .build()
        return suspendCancellableCoroutine { continuation ->
            billing.queryProductDetailsAsync(params) { result, details ->
                if (result.responseCode == BillingResponseCode.OK) {
                    continuation.resume(details.productDetailsList)
                } else {
                    continuation.resumeWithException(result.toException())
                }
            }
        }
    }

    private suspend fun queryOwnedPurchases(
        billing: BillingClient,
        productType: String,
    ): List<PlayPurchase> {
        val params = QueryPurchasesParams.newBuilder().setProductType(productType).build()
        return suspendCancellableCoroutine { continuation ->
            billing.queryPurchasesAsync(params) { result, purchases ->
                if (result.responseCode == BillingResponseCode.OK) {
                    continuation.resume(purchases)
                } else {
                    continuation.resumeWithException(result.toException())
                }
            }
        }
    }

    private fun PlayPurchase.toResult(): PurchaseResult =
        when (purchaseState) {
            PlayPurchase.PurchaseState.PENDING -> PurchaseResult.Pending
            else -> PurchaseResult.Completed(toPurchase())
        }

    private fun PlayPurchase.toPurchase(): Purchase = Purchase(
        productId = products.firstOrNull().orEmpty(),
        transactionId = orderId ?: purchaseToken,
        purchaseToken = purchaseToken,
        purchasedAtMillis = purchaseTime,
        quantity = quantity,
        store = BillingStoreKind.GooglePlay,
    )

    private fun ProductDetails.toPurchaseProduct(): PurchaseProduct {
        val oneTime = oneTimePurchaseOfferDetails
        val phase = subscriptionOfferDetails
            ?.firstOrNull()
            ?.pricingPhases
            ?.pricingPhaseList
            ?.firstOrNull()
        val price = oneTime?.formattedPrice ?: phase?.formattedPrice
        val currency = oneTime?.priceCurrencyCode ?: phase?.priceCurrencyCode
        val resolvedType = when {
            productType == ProductType.SUBS -> PurchaseProductType.AutoRenewableSubscription
            else -> typeHints[productId] ?: PurchaseProductType.NonConsumable
        }
        return PurchaseProduct(
            id = productId,
            title = name,
            description = description,
            priceLabel = price ?: "—",
            currencyCode = currency,
            type = resolvedType,
            subscriptionPeriod = phase?.billingPeriod,
        )
    }

    private fun BillingResult.toException(): PurchaseException {
        val reason = when (responseCode) {
            BillingResponseCode.USER_CANCELED -> PurchaseFailureReason.PaymentDeclined
            BillingResponseCode.BILLING_UNAVAILABLE,
            BillingResponseCode.SERVICE_DISCONNECTED,
            BillingResponseCode.SERVICE_UNAVAILABLE,
            -> PurchaseFailureReason.StoreUnavailable
            BillingResponseCode.ITEM_UNAVAILABLE -> PurchaseFailureReason.ProductNotFound
            BillingResponseCode.ITEM_ALREADY_OWNED -> PurchaseFailureReason.AlreadyOwned
            BillingResponseCode.NETWORK_ERROR -> PurchaseFailureReason.Network
            BillingResponseCode.ERROR -> PurchaseFailureReason.Unknown
            else -> PurchaseFailureReason.Unknown
        }
        return PurchaseException(
            reason = reason,
            message = "Play Billing responded with ${responseCode}: $debugMessage",
        )
    }
}
