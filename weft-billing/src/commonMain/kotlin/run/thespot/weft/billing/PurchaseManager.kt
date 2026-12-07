package run.thespot.weft.billing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The store-neutral purchase surface a Weft screen talks to.
 *
 * ```kotlin
 * val manager = remember { createPurchaseManager(BillingConfig(catalog = catalog)) }
 * LaunchedEffect(manager) { manager.loadProducts(catalog.map(PurchaseProduct::id)) }
 * WeftPurchaseButton(manager = manager, productId = "pro.year")
 * ```
 *
 * One screen may observe several managers (for example a store manager and a development mock),
 * but each manager drives exactly one store connection. [purchase] and [restore] run one at a
 * time; a second call waits instead of opening a second vendor sheet. A call after [close] throws
 * [PurchaseException] with [PurchaseFailureReason.Unsupported].
 *
 * Every method resumes on the caller's dispatcher. On Android the vendor sheet needs a foreground
 * Activity; see `initializeWeftBilling` in the module guide.
 */
public interface PurchaseManager {
    /** The store this manager drives. */
    public val storeKind: BillingStoreKind

    /** The last loaded catalog. Empty until [loadProducts] succeeds. */
    public val products: StateFlow<List<PurchaseProduct>>

    /** The purchases this manager has seen from the store since it was created. */
    public val purchases: StateFlow<List<Purchase>>

    /** The manager lifecycle described by [PurchaseState]. */
    public val state: StateFlow<PurchaseState>

    /**
     * Loads [productIds] into [products].
     *
     * Only products the store offers are returned; ask the store for every id a screen can show so
     * a regional catalog gap is visible as a missing product rather than a failed screen.
     */
    public suspend fun loadProducts(productIds: List<String>): List<PurchaseProduct>

    /**
     * Purchases the loaded product [productId].
     *
     * The product must already be present in [products]; a screen calls [loadProducts] first, so a
     * purchase never resolves a product id the app has not shown.
     */
    public suspend fun purchase(productId: String): PurchaseResult

    /** Reconciles with the store and returns every purchase it currently grants. */
    public suspend fun restore(): List<Purchase>

    /**
     * Reports that the app delivered [purchase].
     *
     * Call it after granting the product. A consumable leaves [purchases] once completed, while a
     * non-consumable or subscription stays as an entitlement.
     */
    public suspend fun complete(purchase: Purchase)

    /** Releases the store connection. Idempotent. */
    public fun close()
}

/**
 * Creates the store adapter this platform can provide.
 *
 * | Platform | Store | Fallback when the store is unavailable |
 * | --- | --- | --- |
 * | Android | Google Play Billing | [`BillingConfig.webCheckoutProvider`], then the mock catalog |
 * | iOS | StoreKit 2 through `WeftBillingKit` | [`BillingConfig.webCheckoutProvider`], then mock |
 * | Desktop (JVM) | Hosted web checkout | Mock |
 * | Web (wasmJs) | Hosted web checkout | Mock |
 *
 * A mock fallback charges nothing. Set [BillingConfig.allowMockFallback] to `false` in a release
 * build that has no store so a missing adapter reports
 * [PurchaseFailureReason.Unsupported] instead of showing an in-memory purchase as a success.
 */
public expect fun createPurchaseManager(config: BillingConfig = BillingConfig()): PurchaseManager

/**
 * The shared [PurchaseManager] over one [PurchaseStore].
 *
 * The class owns the parts every store needs: the catalog cache, a single in-flight operation, the
 * purchases seen so far, and the [PurchaseState] machine. It never interprets receipt material; a
 * store returns the vendor's record and the app's server verifies it.
 */
public class DefaultPurchaseManager public constructor(
    private val store: PurchaseStore,
    private val appAccountToken: String? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : PurchaseManager {
    private val mutableProducts = MutableStateFlow<List<PurchaseProduct>>(emptyList())
    private val mutablePurchases = MutableStateFlow<List<Purchase>>(emptyList())
    private val mutableState = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
    private val operation = Mutex()

    private var closed: Boolean = false

    override val storeKind: BillingStoreKind
        get() = store.kind

    override val products: StateFlow<List<PurchaseProduct>> = mutableProducts.asStateFlow()

    override val purchases: StateFlow<List<Purchase>> = mutablePurchases.asStateFlow()

    override val state: StateFlow<PurchaseState> = mutableState.asStateFlow()

    override suspend fun loadProducts(productIds: List<String>): List<PurchaseProduct> {
        checkOpen()
        if (productIds.isEmpty()) {
            mutableState.value = PurchaseState.Ready(mutableProducts.value)
            return emptyList()
        }
        return operation.withLock {
            mutableState.value = PurchaseState.Loading
            try {
                val loaded = store.queryProducts(productIds)
                mutableProducts.value = loaded
                mutableState.value = PurchaseState.Ready(loaded)
                loaded
            } catch (cause: Throwable) {
                val failure = cause.asPurchaseException()
                mutableState.value = PurchaseState.Failed(failure)
                throw failure
            }
        }
    }

    override suspend fun purchase(productId: String): PurchaseResult {
        checkOpen()
        return operation.withLock {
            val product = mutableProducts.value.firstOrNull { it.id == productId }
                ?: return@withLock PurchaseResult.Failed(
                    PurchaseException(
                        reason = PurchaseFailureReason.ProductNotFound,
                        message = "Product '$productId' is not loaded. Call loadProducts first.",
                    ),
                )
            mutableState.value = PurchaseState.Purchasing(productId)
            val result = try {
                store.purchase(product, appAccountToken = appAccountToken)
            } catch (cause: Throwable) {
                val failure = cause.asPurchaseException()
                mutableState.value = PurchaseState.Failed(failure)
                return@withLock PurchaseResult.Failed(failure)
            }
            when (result) {
                is PurchaseResult.Completed -> {
                    recordPurchase(result.purchase)
                    mutableState.value = PurchaseState.Ready(mutableProducts.value)
                }
                PurchaseResult.Cancelled, PurchaseResult.Pending ->
                    mutableState.value = PurchaseState.Ready(mutableProducts.value)
                is PurchaseResult.Failed -> mutableState.value = PurchaseState.Failed(result.exception)
            }
            result
        }
    }

    override suspend fun restore(): List<Purchase> {
        checkOpen()
        return operation.withLock {
            mutableState.value = PurchaseState.Restoring
            try {
                val restored = store.queryPurchases()
                mutablePurchases.value = mergePurchases(mutablePurchases.value, restored)
                mutableState.value = PurchaseState.Ready(mutableProducts.value)
                restored
            } catch (cause: Throwable) {
                val failure = cause.asPurchaseException()
                mutableState.value = PurchaseState.Failed(failure)
                throw failure
            }
        }
    }

    override suspend fun complete(purchase: Purchase) {
        checkOpen()
        operation.withLock {
            store.complete(purchase)
            val productType = mutableProducts.value.firstOrNull { it.id == purchase.productId }?.type
            if (productType == PurchaseProductType.Consumable) {
                mutablePurchases.value = mutablePurchases.value.filterNot {
                    it.transactionId == purchase.transactionId
                }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        store.close()
        scope.cancel()
    }

    /** Seeds the catalog for a preview or a mock manager without a store round trip. */
    internal fun seedCatalog(products: List<PurchaseProduct>) {
        mutableProducts.value = products
        mutableState.value = PurchaseState.Ready(products)
    }

    private fun recordPurchase(purchase: Purchase) {
        mutablePurchases.value = mergePurchases(mutablePurchases.value, listOf(purchase))
    }

    private fun mergePurchases(existing: List<Purchase>, incoming: List<Purchase>): List<Purchase> {
        val byTransaction = LinkedHashMap<String, Purchase>()
        existing.forEach { byTransaction[it.transactionId] = it }
        incoming.forEach { byTransaction[it.transactionId] = it }
        return byTransaction.values.sortedByDescending(Purchase::purchasedAtMillis)
    }

    private fun checkOpen() {
        if (closed) {
            throw PurchaseException(
                reason = PurchaseFailureReason.Unsupported,
                message = "This purchase manager is closed.",
            )
        }
    }
}

/**
 * An in-memory store for previews, tests, and development builds.
 *
 * It charges nothing and talks to no store: a purchase succeeds immediately and is recorded in this
 * process only. Use it for a Compose preview or a debug build, then install a real manager for a
 * release build.
 */
public class MockPurchaseStore(
    catalog: List<PurchaseProduct>,
    private val nowMillis: () -> Long = { 0L },
    private val failPurchaseWith: PurchaseFailureReason? = null,
) : PurchaseStore {
    private val catalog: List<PurchaseProduct> = catalog.toList()
    private val recorded = mutableListOf<Purchase>()
    private var sequence: Int = 0

    override val kind: BillingStoreKind
        get() = BillingStoreKind.Mock

    override suspend fun queryProducts(productIds: List<String>): List<PurchaseProduct> {
        val requested = productIds.toSet()
        return catalog.filter { it.id in requested }
    }

    override suspend fun purchase(
        product: PurchaseProduct,
        appAccountToken: String?,
    ): PurchaseResult {
        failPurchaseWith?.let { reason ->
            return PurchaseResult.Failed(
                PurchaseException(reason, "The mock store was set to fail a purchase."),
            )
        }
        if (product.type != PurchaseProductType.Consumable &&
            recorded.any { it.productId == product.id && it.revokedAtMillis == null }
        ) {
            return PurchaseResult.Failed(
                PurchaseException(
                    reason = PurchaseFailureReason.AlreadyOwned,
                    message = "The mock store already owns '${product.id}'.",
                ),
            )
        }
        sequence += 1
        val purchase = Purchase(
            productId = product.id,
            transactionId = "mock-${product.id}-$sequence",
            purchaseToken = "mock-token-${product.id}-$sequence",
            purchasedAtMillis = nowMillis(),
            appAccountToken = appAccountToken,
            store = BillingStoreKind.Mock,
        )
        recorded += purchase
        return PurchaseResult.Completed(purchase)
    }

    override suspend fun queryPurchases(): List<Purchase> =
        recorded.filter { it.revokedAtMillis == null }.sortedByDescending(Purchase::purchasedAtMillis)

    override suspend fun complete(purchase: Purchase) {
        recorded.removeAll { it.transactionId == purchase.transactionId }
    }

    override fun close(): Unit = Unit
}

/**
 * A [PurchaseManager] over [MockPurchaseStore], ready to render in a preview.
 *
 * The catalog is already loaded, so a preview shows real product titles and prices without a
 * coroutine or a network call.
 */
public class MockPurchaseManager(
    catalog: List<PurchaseProduct>,
    nowMillis: () -> Long = { 0L },
) : PurchaseManager {
    private val delegate = DefaultPurchaseManager(MockPurchaseStore(catalog, nowMillis))

    init {
        delegate.seedCatalog(catalog)
    }

    override val storeKind: BillingStoreKind
        get() = delegate.storeKind

    override val products: StateFlow<List<PurchaseProduct>>
        get() = delegate.products

    override val purchases: StateFlow<List<Purchase>>
        get() = delegate.purchases

    override val state: StateFlow<PurchaseState>
        get() = delegate.state

    override suspend fun loadProducts(productIds: List<String>): List<PurchaseProduct> =
        delegate.loadProducts(productIds)

    override suspend fun purchase(productId: String): PurchaseResult =
        delegate.purchase(productId)

    override suspend fun restore(): List<Purchase> = delegate.restore()

    override suspend fun complete(purchase: Purchase): Unit = delegate.complete(purchase)

    override fun close(): Unit = delegate.close()
}
