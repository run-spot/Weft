package run.thespot.weft.billing

/**
 * The store a purchase comes from.
 *
 * A manager reports the store it is actually backed by rather than the store an app asked for, so
 * a screen can say where a receipt can be restored instead of guessing from the platform.
 */
public enum class BillingStoreKind {
    /** Google Play Billing on Android. */
    GooglePlay,

    /** StoreKit 2 on iOS. */
    AppleAppStore,

    /** A hosted web checkout opened in a browser (Desktop and Web builds). */
    WebCheckout,

    /** An in-memory store used by previews, tests, and development builds. It charges nothing. */
    Mock,

    /** No store is available on this runtime; purchases report
     * [PurchaseFailureReason.Unsupported]. */
    Unsupported,
}

/** What a product is, using the vocabulary both app stores share. */
public enum class PurchaseProductType {
    /** A product the user buys repeatedly, such as coins; the purchase is consumed after delivery. */
    Consumable,

    /** A one-time product the user keeps, such as a permanent feature unlock. */
    NonConsumable,

    /** A subscription that renews until the user cancels it. */
    AutoRenewableSubscription,

    /** A subscription with a fixed term the user buys again, such as a one-year pass. */
    NonRenewingSubscription,

    /** The store did not report a recognized product type. */
    Unknown,
}

/**
 * One purchasable product as the store describes it.
 *
 * @param id the store's product identifier, configured in Play Console or App Store Connect.
 * @param title the store-localized product name.
 * @param description the store-localized description.
 * @param priceLabel the store-localized price including its currency symbol, ready to display.
 * @param currencyCode the ISO 4217 code when the store reports one.
 * @param type the product type; see [PurchaseProductType].
 * @param subscriptionPeriod the ISO 8601 duration of one subscription period (`P1M`), when the
 *   product is a subscription.
 */
public data class PurchaseProduct(
    public val id: String,
    public val title: String,
    public val description: String,
    public val priceLabel: String,
    public val currencyCode: String? = null,
    public val type: PurchaseProductType = PurchaseProductType.Unknown,
    public val subscriptionPeriod: String? = null,
) {
    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(title.isNotBlank()) { "title must not be blank" }
        require(description.isNotBlank()) { "description must not be blank" }
        require(priceLabel.isNotBlank()) { "priceLabel must not be blank" }
        require(currencyCode == null || currencyCode.isNotBlank()) {
            "currencyCode must not be blank when present"
        }
        require(subscriptionPeriod == null || subscriptionPeriod.isNotBlank()) {
            "subscriptionPeriod must not be blank when present"
        }
    }
}

/**
 * One completed or restored purchase.
 *
 * The record keeps the store's receipt material instead of interpreting it: [purchaseToken] is the
 * Play purchase token the app's server verifies with Google Play, and [transactionJws] is the
 * StoreKit 2 JWS representation the app's server verifies with Apple. The library never validates a
 * receipt itself and never stores one on disk.
 *
 * @param productId the purchased product.
 * @param transactionId the store's transaction identifier (`orderId` on Play when present).
 * @param purchaseToken the Play purchase token, when the store is Google Play.
 * @param transactionJws the StoreKit 2 signed transaction, when the store is the App Store.
 * @param purchasedAtMillis the store's purchase time in epoch milliseconds.
 * @param expiresAtMillis the end of the paid period for a subscription, when the store reports it.
 * @param revokedAtMillis when a refund or revocation was reported, if it was.
 * @param quantity how many units the transaction covers.
 * @param appAccountToken the account token the app attached, when it did.
 * @param store where the purchase came from.
 * @param environment the store's environment label (`Production`, `Sandbox`), when the platform
 *   reports one.
 */
public data class Purchase(
    public val productId: String,
    public val transactionId: String,
    public val purchaseToken: String? = null,
    public val transactionJws: String? = null,
    public val purchasedAtMillis: Long,
    public val expiresAtMillis: Long? = null,
    public val revokedAtMillis: Long? = null,
    public val quantity: Int = 1,
    public val appAccountToken: String? = null,
    public val store: BillingStoreKind = BillingStoreKind.Unsupported,
    public val environment: String? = null,
) {
    init {
        require(productId.isNotBlank()) { "productId must not be blank" }
        require(transactionId.isNotBlank()) { "transactionId must not be blank" }
        require(purchasedAtMillis >= 0) { "purchasedAtMillis must not be negative" }
        require(quantity > 0) { "quantity must be positive" }
    }

    /**
     * Whether this purchase still grants its product at [nowMillis].
     *
     * A non-consumable has no expiry and stays active until it is revoked. A subscription is active
     * until its reported period ends; the store, not this library, decides renewals, so a lapsed
     * record is refreshed through [PurchaseManager.restore] rather than extended locally.
     */
    public fun isActiveAt(nowMillis: Long): Boolean {
        if (revokedAtMillis != null && revokedAtMillis <= nowMillis) return false
        val expiresAt = expiresAtMillis ?: return true
        return expiresAt > nowMillis
    }
}

/** Why a store operation failed. */
public enum class PurchaseFailureReason {
    /** The runtime has no store adapter (for example a Web build without a checkout provider). */
    Unsupported,

    /** The store adapter exists but needs configuration, such as a foreground Activity on Android. */
    NotConfigured,

    /** The store does not offer the requested product for this account or storefront. */
    ProductNotFound,

    /** The account already owns a non-consumable or active subscription. */
    AlreadyOwned,

    /** The store itself is unavailable, for example because billing is not supported on the device. */
    StoreUnavailable,

    /** The request could not reach the store or the app's verification endpoint. */
    Network,

    /** The payment method was declined or the payment failed. */
    PaymentDeclined,

    /** The store returned a transaction this library or the app's server could not verify. */
    VerificationFailed,

    /** The checkout ended without a usable result before the timeout. */
    TimedOut,

    /** The failure does not match a more specific reason. */
    Unknown,
}

/**
 * A purchase failure the app can show or branch on.
 *
 * @param reason the branchable reason; see [PurchaseFailureReason].
 * @param message an operator-facing explanation. It is not localized, so a screen should map
 *   [reason] to its own copy.
 * @param cause the platform exception, when one exists.
 */
public class PurchaseException(
    public val reason: PurchaseFailureReason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The outcome of one [PurchaseManager.purchase] call. */
public sealed interface PurchaseResult {
    /** The store completed the purchase; the record carries the receipt material. */
    public data class Completed(public val purchase: Purchase) : PurchaseResult

    /** The store accepted the purchase but has not finished processing it yet. */
    public data object Pending : PurchaseResult

    /** The user dismissed the purchase sheet. Nothing was charged. */
    public data object Cancelled : PurchaseResult

    /** The purchase failed; [exception] carries the reason. */
    public data class Failed(public val exception: PurchaseException) : PurchaseResult
}

/**
 * The observable lifecycle of a [PurchaseManager].
 *
 * [products] and [purchases] on the manager always carry the last known catalog and entitlements;
 * this state exists for a screen that needs one value to render ("loading", "ready", "purchasing").
 */
public sealed interface PurchaseState {
    /** Nothing has been loaded yet. */
    public data object Idle : PurchaseState

    /** A catalog request is in flight. */
    public data object Loading : PurchaseState

    /** The catalog is loaded and the manager is not in another operation. */
    public data class Ready(public val products: List<PurchaseProduct>) : PurchaseState

    /** A purchase is in flight for [productId]. */
    public data class Purchasing(public val productId: String) : PurchaseState

    /** A restore is in flight. */
    public data object Restoring : PurchaseState

    /** The last operation failed; [failure] says why. A later success replaces this state. */
    public data class Failed(public val failure: PurchaseException) : PurchaseState
}

/** The Koin-free configuration passed to [createPurchaseManager]. */
public data class BillingConfig(
    /** The catalog a store-less runtime (Desktop, Web) should offer, and the one a mock offers. */
    public val catalog: List<PurchaseProduct> = emptyList(),
    /** A hosted web checkout for Desktop and Web builds; `null` falls back to the mock store. */
    public val webCheckoutProvider: WebCheckoutProvider? = null,
    /** The account token attached to a purchase, when the app tracks one. */
    public val appAccountToken: String? = null,
    /**
     * Whether a store-less runtime may fall back to the mock store. It charges nothing, so a build
     * that shows prices from it must be a development or preview build; setting this to `false`
     * makes purchases report [PurchaseFailureReason.Unsupported] instead.
     */
    public val allowMockFallback: Boolean = true,
)
