package run.thespot.weft.demo.feature.billing

import run.thespot.weft.billing.PurchaseProduct
import run.thespot.weft.billing.PurchaseProductType

/**
 * The products the billing demo offers.
 *
 * These identifiers and prices are the demo's own fixed sample: the App Store and Play Console have
 * no such products, so a store-backed manager honestly reports an empty catalog until the app
 * registers real ones. The mock store serves exactly this list and charges nothing.
 */
internal val demoBillingCatalog: List<PurchaseProduct> = listOf(
    PurchaseProduct(
        id = "demo.coins.100",
        title = "100 coins",
        description = "A consumable coin pack, the demo's sample consumable product.",
        priceLabel = "₩1,200",
        currencyCode = "KRW",
        type = PurchaseProductType.Consumable,
    ),
    PurchaseProduct(
        id = "demo.pro.year",
        title = "Pro for a year",
        description = "A one-time permanent unlock, the demo's sample non-consumable product.",
        priceLabel = "₩12,000",
        currencyCode = "KRW",
        type = PurchaseProductType.NonConsumable,
    ),
    PurchaseProduct(
        id = "demo.pro.monthly",
        title = "Pro monthly",
        description = "A monthly subscription, the demo's sample auto-renewable product.",
        priceLabel = "₩2,500",
        currencyCode = "KRW",
        type = PurchaseProductType.AutoRenewableSubscription,
        subscriptionPeriod = "P1M",
    ),
)

/** The product IDs the demo asks the store for, in catalog order. */
internal val demoBillingProductIds: List<String> = demoBillingCatalog.map(PurchaseProduct::id)
