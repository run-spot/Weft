@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package run.thespot.weft.billing

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import swiftPMImport.run.thespot.weft.weft.billing.WeftBillingBridgeFailure
import swiftPMImport.run.thespot.weft.weft.billing.WeftBillingProductRecord
import swiftPMImport.run.thespot.weft.weft.billing.WeftBillingStoreKitBridge
import swiftPMImport.run.thespot.weft.weft.billing.WeftBillingTransactionRecord

/**
 * StoreKit 2 behind [PurchaseStore], through the `WeftBillingKit` Swift package.
 *
 * StoreKit 2 is a Swift-only API, so the module keeps an Objective-C-visible Swift façade
 * (`WeftBillingKit`) and this Kotlin adapter converts its records into the shared models. The façade
 * owns the `Product.products`, `Product.purchase`, `AppStore.sync`, and `Transaction` calls; this
 * adapter owns the Kotlin result mapping and never sees a StoreKit type.
 *
 * The signed transaction (`transactionJws`) is kept for the app's server, which verifies it with
 * Apple. The library does not verify a receipt locally.
 */
internal class StoreKitPurchaseStore(
    private val bridge: WeftBillingStoreKitBridge,
    private val appAccountToken: String? = null,
) : PurchaseStore {
    override val kind: BillingStoreKind
        get() = BillingStoreKind.AppleAppStore

    override suspend fun queryProducts(productIds: List<String>): List<PurchaseProduct> {
        ensureAvailable()
        return suspendCancellableCoroutine { continuation ->
            bridge.loadProductsWithProductIds(productIds) { records, failure ->
                if (continuation.isActive) {
                    if (failure != null) {
                        continuation.resumeWithException(failure.toException())
                    } else {
                        continuation.resume(records.orEmpty().productRecords().map { it.toPurchaseProduct() })
                    }
                }
            }
        }
    }

    override suspend fun purchase(
        product: PurchaseProduct,
        appAccountToken: String?,
    ): PurchaseResult {
        ensureAvailable()
        return suspendCancellableCoroutine { continuation ->
            bridge.purchaseProductWithId(
                productId = product.id,
                appAccountToken = appAccountToken ?: this.appAccountToken,
            ) { record, status, failure ->
                if (continuation.isActive) {
                    val result = if (failure != null) {
                        PurchaseResult.Failed(failure.toException())
                    } else {
                        when (status) {
                            "purchased" -> record?.let {
                                PurchaseResult.Completed(it.toPurchase())
                            } ?: PurchaseResult.Failed(
                                PurchaseException(
                                    reason = PurchaseFailureReason.VerificationFailed,
                                    message = "StoreKit reported a purchase without a transaction.",
                                ),
                            )
                            "pending" -> PurchaseResult.Pending
                            "cancelled" -> PurchaseResult.Cancelled
                            else -> PurchaseResult.Failed(
                                PurchaseException(
                                    reason = PurchaseFailureReason.Unknown,
                                    message = "StoreKit returned an unrecognized purchase status.",
                                ),
                            )
                        }
                    }
                    continuation.resume(result)
                }
            }
        }
    }

    override suspend fun queryPurchases(): List<Purchase> {
        ensureAvailable()
        return suspendCancellableCoroutine { continuation ->
            bridge.restoreWithCompletion { records, failure ->
                if (continuation.isActive) {
                    if (failure != null) {
                        continuation.resumeWithException(failure.toException())
                    } else {
                        continuation.resume(records.orEmpty().transactionRecords().map { it.toPurchase() })
                    }
                }
            }
        }
    }

    override suspend fun complete(purchase: Purchase) {
        ensureAvailable()
        suspendCancellableCoroutine { continuation ->
            bridge.finishTransactionWithId(purchase.transactionId) { accepted, failure ->
                if (continuation.isActive) {
                    if (accepted) {
                        continuation.resume(Unit)
                    } else {
                        continuation.resumeWithException(
                            failure?.toException() ?: PurchaseException(
                                reason = PurchaseFailureReason.Unknown,
                                message = "StoreKit could not finish the transaction.",
                            ),
                        )
                    }
                }
            }
        }
    }

    override fun close() = Unit

    private fun ensureAvailable() {
        if (bridge.availability() != "available") {
            throw PurchaseException(
                reason = PurchaseFailureReason.Unsupported,
                message = "StoreKit 2 requires iOS 15 or newer.",
            )
        }
    }
}

private fun List<*>.productRecords(): List<WeftBillingProductRecord> =
    filterIsInstance<WeftBillingProductRecord>()

private fun List<*>.transactionRecords(): List<WeftBillingTransactionRecord> =
    filterIsInstance<WeftBillingTransactionRecord>()

private fun WeftBillingProductRecord.toPurchaseProduct(): PurchaseProduct = PurchaseProduct(
    id = productId,
    title = displayName,
    description = productDescription,
    priceLabel = displayPrice,
    currencyCode = currencyCode,
    type = when (productType) {
        "consumable" -> PurchaseProductType.Consumable
        "non_consumable" -> PurchaseProductType.NonConsumable
        "auto_renewable_subscription" -> PurchaseProductType.AutoRenewableSubscription
        "non_renewing_subscription" -> PurchaseProductType.NonRenewingSubscription
        else -> PurchaseProductType.Unknown
    },
    subscriptionPeriod = subscriptionPeriod,
)

private fun WeftBillingTransactionRecord.toPurchase(): Purchase = Purchase(
    productId = productId,
    transactionId = transactionId,
    transactionJws = jwsRepresentation,
    purchasedAtMillis = purchaseDateMillis,
    expiresAtMillis = expirationDateMillis?.longValue,
    revokedAtMillis = revocationDateMillis?.longValue,
    quantity = quantity.toInt(),
    appAccountToken = appAccountToken,
    store = BillingStoreKind.AppleAppStore,
    environment = environment,
)

private fun WeftBillingBridgeFailure.toException(): PurchaseException = PurchaseException(
    reason = when (code) {
        "unsupported" -> PurchaseFailureReason.Unsupported
        "not_configured" -> PurchaseFailureReason.NotConfigured
        "product_not_found" -> PurchaseFailureReason.ProductNotFound
        "already_owned" -> PurchaseFailureReason.AlreadyOwned
        "store_unavailable" -> PurchaseFailureReason.StoreUnavailable
        "network" -> PurchaseFailureReason.Network
        "payment_declined" -> PurchaseFailureReason.PaymentDeclined
        "verification_failed" -> PurchaseFailureReason.VerificationFailed
        "timed_out" -> PurchaseFailureReason.TimedOut
        else -> PurchaseFailureReason.Unknown
    },
    message = message,
)

/**
 * The iOS bridge for a hosted checkout when an app routes a payment through its own web flow.
 *
 * It opens through `UIApplication`, so the user leaves for Safari and comes back through the app's
 * URL scheme; the URL handler builds the callback with [parseCheckoutCallback] and delivers it.
 */
public class IosExternalCheckoutBridge : ExternalCheckoutBridge {
    private val mutableCallbacks = MutableSharedFlow<ExternalCheckoutCallback>(extraBufferCapacity = 16)

    override val callbacks: Flow<ExternalCheckoutCallback> = mutableCallbacks.asSharedFlow()

    override suspend fun open(url: String): Boolean = suspendCancellableCoroutine { continuation ->
        val target = NSURL.URLWithString(url)
        if (target == null) {
            continuation.resume(false)
            return@suspendCancellableCoroutine
        }
        UIApplication.sharedApplication.openURL(
            url = target,
            options = emptyMap<Any?, Any>(),
            completionHandler = { accepted ->
                if (continuation.isActive) continuation.resume(accepted)
            },
        )
    }

    override fun deliverCallback(callback: ExternalCheckoutCallback) {
        mutableCallbacks.tryEmit(callback)
    }
}

/** The iOS checkout bridge; iOS shows the payment in the system browser. */
public actual fun defaultExternalCheckoutBridge(): ExternalCheckoutBridge =
    IosExternalCheckoutBridge()

/**
 * The iOS store strategy: StoreKit 2 when the OS supports it, a hosted checkout when configured,
 * then the mock catalog when the build allows it.
 */
public actual fun createPurchaseManager(config: BillingConfig): PurchaseManager {
    val storeKitBridge = WeftBillingStoreKitBridge()
    val store: PurchaseStore = when {
        storeKitBridge.availability() == "available" -> StoreKitPurchaseStore(
            bridge = storeKitBridge,
            appAccountToken = config.appAccountToken,
        )
        config.webCheckoutProvider != null -> WebCheckoutPurchaseStore(
            catalog = config.catalog,
            provider = config.webCheckoutProvider,
            appAccountToken = config.appAccountToken,
        )
        config.allowMockFallback -> MockPurchaseStore(config.catalog)
        else -> UnsupportedPurchaseStore(
            detail = "StoreKit 2 is unavailable and no WebCheckoutProvider is configured.",
        )
    }
    return DefaultPurchaseManager(store, config.appAccountToken)
}
