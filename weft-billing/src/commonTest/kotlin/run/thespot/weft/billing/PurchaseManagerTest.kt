package run.thespot.weft.billing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private val yearPass = PurchaseProduct(
    id = "pro.year",
    title = "One-year pass",
    description = "Unlocks every feature for one year.",
    priceLabel = "₩12,000",
    currencyCode = "KRW",
    type = PurchaseProductType.NonConsumable,
)

private val coinPack = PurchaseProduct(
    id = "coins.100",
    title = "100 coins",
    description = "A hundred coins.",
    priceLabel = "₩1,100",
    currencyCode = "KRW",
    type = PurchaseProductType.Consumable,
)

private val monthly = PurchaseProduct(
    id = "pro.monthly",
    title = "Monthly pass",
    description = "Renews every month.",
    priceLabel = "₩3,300",
    currencyCode = "KRW",
    type = PurchaseProductType.AutoRenewableSubscription,
    subscriptionPeriod = "P1M",
)

class MockPurchaseStoreTest {
    @Test
    fun queryProductsReturnsOnlyRequestedProducts() = runTest {
        val store = MockPurchaseStore(listOf(yearPass, coinPack, monthly))
        val products = store.queryProducts(listOf("pro.year", "missing"))
        assertEquals(listOf("pro.year"), products.map { it.id })
    }

    @Test
    fun purchaseRecordsACompletedPurchase() = runTest {
        val store = MockPurchaseStore(listOf(yearPass), nowMillis = { 1_000L })
        val result = store.purchase(yearPass, appAccountToken = "account-1")
        val completed = assertIs<PurchaseResult.Completed>(result)
        assertEquals("pro.year", completed.purchase.productId)
        assertEquals("account-1", completed.purchase.appAccountToken)
        assertEquals(BillingStoreKind.Mock, completed.purchase.store)
        assertEquals(1_000L, completed.purchase.purchasedAtMillis)
        assertEquals(1, store.queryPurchases().size)
    }

    @Test
    fun aSecondNonConsumablePurchaseIsAlreadyOwned() = runTest {
        val store = MockPurchaseStore(listOf(yearPass))
        store.purchase(yearPass, appAccountToken = null)
        val result = store.purchase(yearPass, appAccountToken = null)
        val failure = assertIs<PurchaseResult.Failed>(result)
        assertEquals(PurchaseFailureReason.AlreadyOwned, failure.exception.reason)
    }

    @Test
    fun aConsumableCanBeBoughtAgain() = runTest {
        val store = MockPurchaseStore(listOf(coinPack))
        assertIs<PurchaseResult.Completed>(store.purchase(coinPack, appAccountToken = null))
        assertIs<PurchaseResult.Completed>(store.purchase(coinPack, appAccountToken = null))
        assertEquals(2, store.queryPurchases().size)
    }

    @Test
    fun completeRemovesTheRecordedPurchase() = runTest {
        val store = MockPurchaseStore(listOf(yearPass))
        val purchase = assertIs<PurchaseResult.Completed>(
            store.purchase(yearPass, appAccountToken = null),
        ).purchase
        store.complete(purchase)
        assertTrue(store.queryPurchases().isEmpty())
    }

    @Test
    fun injectedFailureIsReported() = runTest {
        val store = MockPurchaseStore(
            listOf(yearPass),
            failPurchaseWith = PurchaseFailureReason.Network,
        )
        val result = store.purchase(yearPass, appAccountToken = null)
        val failure = assertIs<PurchaseResult.Failed>(result)
        assertEquals(PurchaseFailureReason.Network, failure.exception.reason)
    }
}

class DefaultPurchaseManagerTest {
    @Test
    fun loadProductsFillsTheCatalogAndState() = runTest {
        val manager = DefaultPurchaseManager(MockPurchaseStore(listOf(yearPass, coinPack)))
        val loaded = manager.loadProducts(listOf("pro.year", "coins.100"))
        assertEquals(2, loaded.size)
        assertEquals(2, manager.products.value.size)
        assertIs<PurchaseState.Ready>(manager.state.value)
        manager.close()
    }

    @Test
    fun purchaseRequiresALoadedProduct() = runTest {
        val manager = DefaultPurchaseManager(MockPurchaseStore(listOf(yearPass)))
        val result = manager.purchase("pro.year")
        val failure = assertIs<PurchaseResult.Failed>(result)
        assertEquals(PurchaseFailureReason.ProductNotFound, failure.exception.reason)
        manager.close()
    }

    @Test
    fun purchaseRecordsThePurchaseAndReturnsToReady() = runTest {
        val manager = DefaultPurchaseManager(MockPurchaseStore(listOf(yearPass)))
        manager.loadProducts(listOf("pro.year"))
        val result = manager.purchase("pro.year")
        assertIs<PurchaseResult.Completed>(result)
        assertEquals(1, manager.purchases.value.size)
        assertIs<PurchaseState.Ready>(manager.state.value)
        manager.close()
    }

    @Test
    fun restoreMergesInsteadOfReplacingKnownPurchases() = runTest {
        val manager = DefaultPurchaseManager(MockPurchaseStore(listOf(yearPass, coinPack)))
        manager.loadProducts(listOf("pro.year", "coins.100"))
        manager.purchase("coins.100")
        val restored = manager.restore()
        assertEquals(1, restored.size)
        assertEquals(1, manager.purchases.value.size)
        manager.close()
    }

    @Test
    fun completingAConsumableDropsItsEntitlement() = runTest {
        val manager = DefaultPurchaseManager(MockPurchaseStore(listOf(coinPack)))
        manager.loadProducts(listOf("coins.100"))
        val purchase = assertIs<PurchaseResult.Completed>(
            manager.purchase("coins.100"),
        ).purchase
        manager.complete(purchase)
        assertTrue(manager.purchases.value.isEmpty())
        manager.close()
    }

    @Test
    fun completingANonConsumableKeepsTheEntitlement() = runTest {
        val manager = DefaultPurchaseManager(MockPurchaseStore(listOf(yearPass)))
        manager.loadProducts(listOf("pro.year"))
        val purchase = assertIs<PurchaseResult.Completed>(manager.purchase("pro.year")).purchase
        manager.complete(purchase)
        assertEquals(1, manager.purchases.value.size)
        manager.close()
    }

    @Test
    fun aClosedManagerRejectsFurtherWork() = runTest {
        val manager = DefaultPurchaseManager(MockPurchaseStore(listOf(yearPass)))
        manager.close()
        val failure = assertFailsWith<PurchaseException> {
            manager.loadProducts(listOf("pro.year"))
        }
        assertEquals(PurchaseFailureReason.Unsupported, failure.reason)
    }
}

class MockPurchaseManagerTest {
    @Test
    fun theMockManagerRendersACatalogWithoutLoading() {
        val manager = MockPurchaseManager(listOf(yearPass))
        assertEquals(listOf("pro.year"), manager.products.value.map { it.id })
        assertIs<PurchaseState.Ready>(manager.state.value)
        manager.close()
    }
}
