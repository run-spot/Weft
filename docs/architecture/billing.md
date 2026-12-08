# Billing and purchases

`:weft-billing` puts one purchase surface over Google Play Billing, StoreKit 2, and a hosted browser
checkout. It is a bridge library: the app owns its catalog, its store account, and its entitlement
server, and the module owns the store connection and the purchase lifecycle.

## Contract

`PurchaseManager` is the screen-facing API:

```kotlin
val manager = remember { createPurchaseManager(BillingConfig(catalog = catalog)) }
LaunchedEffect(manager) { manager.loadProducts(catalog.map(PurchaseProduct::id)) }
WeftPurchaseButton(manager = manager, productId = "pro.year") { result ->
    if (result is PurchaseResult.Completed) api.verify(result.purchase)
}
```

- `products` and `purchases` are `StateFlow`s; `state` is a `PurchaseState` (`Idle`, `Loading`,
  `Ready`, `Purchasing`, `Restoring`, `Failed`) for screens that render one value.
- `purchase(productId)` answers with `Completed`, `Pending`, `Cancelled`, or `Failed`. A user
  dismissal is `Cancelled`, not a failure.
- `restore()` reconciles with the store and returns every purchase it currently grants.
- `complete(purchase)` reports delivery: Play consumes a consumable or acknowledges anything else,
  and StoreKit finishes the transaction. A consumable leaves `purchases` when completed.
- One manager drives one store connection and one purchase runs at a time; a second call waits.

A `Purchase` keeps the store's receipt material — the Play purchase token or the StoreKit JWS — and
nothing else. The library does not verify receipts, does not store them on disk, and does not grant
entitlements.

## Platform matrix

| Platform | Store | Behavior |
| --- | --- | --- |
| Android | Google Play Billing 8.3.0 | `initializeWeftBilling(context)` once, then `attachWeftBillingActivity(activity)` while a buying screen is visible. Product lookup asks both Play product types. |
| iOS | StoreKit 2 through `WeftBillingKit` | Objective-C-visible Swift façade; requires iOS 15+ (the library publishes iOS 16.1). |
| Desktop (JVM) | Hosted web checkout | `java.awt.Desktop` opens the browser. |
| Web (wasmJs) | Hosted web checkout | `window.open` opens a popup; a full-page redirect is read with `deliverReturnUrl()`. |
| Any | Mock | In-memory store for previews and development; charges nothing. |

When the platform store is unavailable, the manager falls back to a configured
`WebCheckoutProvider`, then to the mock catalog when `BillingConfig.allowMockFallback` is true. A
release build with no store sets it to `false` so a purchase reports `Unsupported` instead of
showing an in-memory success.

## Store facts that shape the API

- Play does not report whether a product is consumable or a subscription's expiry. The app catalog's
  `PurchaseProductType` decides whether `complete` consumes or acknowledges, and the app server owns
  the subscription end date. An unknown product is acknowledged, never consumed.
- Play delivers a purchase to the Activity's purchase listener; a purchase started without a
  foreground Activity reports `NotConfigured` rather than presenting a sheet from a dead window.
- StoreKit 2 can only be called from Swift. `WeftBillingKit` owns the async StoreKit calls, keeps
  the transactions it reported so `finish(transactionId:)` can finish them, and exposes only
  Objective-C-compatible classes and completion handlers. `Transaction.jwsRepresentation` is read on
  iOS 16 and newer; an older OS returns an empty string so the app server never trusts it.
- The App Store and Play products must already exist in App Store Connect and Play Console; this
  library cannot create or configure a product.

## Hosted web checkout

Desktop and Web take payments the way a website does: the app's server creates the payment and
builds the URL, the module opens it and waits.

```kotlin
val provider = HostedCheckoutProvider(
    bridge = defaultExternalCheckoutBridge(),
    checkoutUrl = { request -> "https://api.example.com/checkout/${request.product.id}" },
    verifier = { request -> api.paymentStatus(request.correlationId!!) },
)
val manager = createPurchaseManager(BillingConfig(webCheckoutProvider = provider, catalog = catalog))
```

- `WebCheckoutProvider` builds sessions; `HostedCheckoutProvider` is the shipped implementation over
  an `ExternalCheckoutBridge` and an optional `WebCheckoutVerifier`.
- A session completes on a matching callback, on a final verifier answer, on `cancel()`, or with
  `Pending` when `timeoutMillis` passes.
- `ExternalCheckoutBridge` opens the URL and receives callbacks. Android starts an `ACTION_VIEW`
  intent, iOS opens `UIApplication`, Desktop uses `java.awt.Desktop`, and Web opens a popup.
- `parseCheckoutCallback(url, fields)` turns a return URL into an `ExternalCheckoutCallback`.
  `CheckoutVendors.TossPayments`, `PortOne`, `Stripe`, and `LemonSqueezy` carry those vendors'
  parameter names: `orderId`/`paymentKey`, `merchant_uid`/`imp_uid`, `session_id`, and `order_id`.
- A callback is a claim. The app's server verifies the payment with the vendor before granting the
  product; `WebCheckoutPurchaseStore` remembers completed checkouts only so a screen can reconcile
  in the current process.

Vendor secrets, webhook signing keys, and payment-creation calls stay on the app's server. The
module ships no endpoint and no key.

## Compose surface

`WeftPurchaseButton(manager, productId)` reads the catalog and state, disables itself while the
product is missing or a purchase is in flight, and reports the result. It draws Compose foundation
primitives only, so it works before a design system is installed; an app that has one wraps it or
reuses `WeftPurchaseButtonContent` inside its own button.

The button also draws its own text: the title is the verb followed by the localized price
(`Buy · ₩1,100`), and the subtitle is the store product title. A screen that already lays the
product name or the price out in its own rows turns the matching line off with
`showPriceInTitle = false` or `showProductTitle = false` and draws it once. Both flags default to
`true`, so a call that passes neither keeps the previous two-line button.

## Validation and limits

- Shared tests cover the mock store, the manager state machine, the hosted-checkout session
  (callback match, cancel, timeout, verifier), callback parsing for all four vendors, and the
  web-checkout store.
- The iOS framework link builds `WeftBillingKit` against StoreKit on a macOS host, and the Swift
  package has its own tests over a fake driver.
- Not validated here: a live Play or App Store purchase, a real hosted payment, receipt
  verification against Google or Apple, and device restore with an account that owns products. Those
  need store accounts, a device, and the app's server.
