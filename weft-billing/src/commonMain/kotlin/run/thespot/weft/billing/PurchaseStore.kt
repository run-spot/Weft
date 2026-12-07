package run.thespot.weft.billing

/**
 * The platform store behind a [PurchaseManager].
 *
 * A store owns one vendor connection — Google Play Billing, StoreKit 2, a hosted web checkout, or
 * the in-memory mock — and does exactly what that vendor can do, without adding manager state. The
 * shared [DefaultPurchaseManager] adds the catalog cache, one-operation-at-a-time rule, and state
 * flow on top, so a platform adapter stays small and a test can inject a fake store.
 *
 * An implementation reports expected failures as [PurchaseException] and never leaks vendor types:
 * a Play `BillingResult` becomes [PurchaseFailureReason.Network] or
 * [PurchaseFailureReason.PaymentDeclined], not a response code.
 *
 * A store is single-use per manager and is closed by [PurchaseManager.close].
 */
public interface PurchaseStore {
    /** The store this adapter talks to. */
    public val kind: BillingStoreKind

    /**
     * Resolves [productIds] against the vendor catalog.
     *
     * Returns only products the store actually offers; a caller decides whether a missing id is an
     * error. Throws [PurchaseException] when the store itself cannot be reached.
     */
    public suspend fun queryProducts(productIds: List<String>): List<PurchaseProduct>

    /**
     * Starts one purchase for [product].
     *
     * The store may present vendor UI (a Play purchase sheet, a StoreKit sheet, or a browser
     * checkout) and returns when that UI reports an outcome. A user dismissal is
     * [PurchaseResult.Cancelled], not a failure.
     */
    public suspend fun purchase(
        product: PurchaseProduct,
        appAccountToken: String?,
    ): PurchaseResult

    /**
     * Returns the purchases the store currently grants to this account, including subscriptions
     * that renewed outside the app.
     */
    public suspend fun queryPurchases(): List<Purchase>

    /**
     * Marks [purchase] delivered.
     *
     * Play acknowledges a non-consumable or consumes a consumable, and StoreKit finishes the
     * transaction; a hosted checkout has nothing to acknowledge, so it may do nothing. A store
     * throws [PurchaseException] when acknowledging fails and the purchase stays unacknowledged.
     */
    public suspend fun complete(purchase: Purchase)

    /** Releases the vendor connection. Called once from [PurchaseManager.close]. */
    public fun close()
}

/** A store that performs no vendor call; every operation reports [PurchaseFailureReason.Unsupported]. */
internal class UnsupportedPurchaseStore(
    override val kind: BillingStoreKind = BillingStoreKind.Unsupported,
    private val detail: String = "No billing store is available on this platform.",
) : PurchaseStore {
    override suspend fun queryProducts(productIds: List<String>): List<PurchaseProduct> =
        throw PurchaseException(PurchaseFailureReason.Unsupported, detail)

    override suspend fun purchase(
        product: PurchaseProduct,
        appAccountToken: String?,
    ): PurchaseResult = PurchaseResult.Failed(
        PurchaseException(PurchaseFailureReason.Unsupported, detail),
    )

    override suspend fun queryPurchases(): List<Purchase> =
        throw PurchaseException(PurchaseFailureReason.Unsupported, detail)

    override suspend fun complete(purchase: Purchase): Unit =
        throw PurchaseException(PurchaseFailureReason.Unsupported, detail)

    override fun close(): Unit = Unit
}

/** Converts an unexpected platform failure into a branchable [PurchaseException]. */
internal fun Throwable.asPurchaseException(): PurchaseException = when (this) {
    is PurchaseException -> this
    else -> PurchaseException(
        reason = PurchaseFailureReason.Unknown,
        message = "The billing operation failed unexpectedly.",
        cause = this,
    )
}
