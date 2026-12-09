# `:weft-billing` Library

## Role

`weft-billing` gives a Weft app one purchase surface over Google Play Billing, StoreKit 2, and a
hosted browser checkout. The module owns the product catalog cache, the one-purchase-at-a-time
lifecycle, the purchase and restore models, the failure vocabulary, and a Compose purchase button.
It is published as `run.thespot.weft:weft-billing`.

The module does not own entitlements. A completed purchase carries the store's receipt material —
the Play purchase token and the StoreKit signed transaction — and the app's server verifies it
before the app grants anything. No receipt is stored on disk and no vendor secret ships in the
artifact.

Desktop and Web are not stubbed out. They take a hosted checkout (Toss Payments, PortOne, Stripe,
Lemon Squeezy, or the app's own page) through `WebCheckoutProvider`, open it with
`ExternalCheckoutBridge`, and settle it from a deep-link callback or the app server's polling.
Without a provider they fall back to the mock store, which charges nothing.

The module contributes no `WeftPlugin`: a purchase manager is a screen-scoped store connection with
an app-supplied catalog, not a process-wide capability.

## Entry points

- `BillingModels.kt` — `PurchaseProduct`, `PurchaseProductType`, `Purchase`, `PurchaseResult`,
  `PurchaseFailureReason`, `PurchaseException`, `PurchaseState`, `BillingStoreKind`, and
  `BillingConfig`.
- `PurchaseManager.kt` — the `PurchaseManager` contract, the platform
  `createPurchaseManager(config)`, `DefaultPurchaseManager`, `MockPurchaseStore`, and
  `MockPurchaseManager`.
- `PurchaseStore.kt` — the `PurchaseStore` platform SPI and the unsupported store.
- `WebCheckout.kt` — `WebCheckoutProvider`, `WebCheckoutRequest`, `WebCheckoutResult`,
  `WebCheckoutSession`, `ExternalCheckoutBridge`, `ExternalCheckoutCallback`, `parseCheckoutCallback`,
  `CheckoutCallbackFields`, `HostedCheckoutProvider`, `WebCheckoutVerifier`, and
  `WebCheckoutPurchaseStore`.
- `WeftPurchaseButton.kt` — the `@Composable WeftPurchaseButton(manager, productId, ...)` and
  the two text flags that let a screen own the product name and the price
  (`showPriceInTitle`, `showProductTitle`; both default to `true`).
- `androidMain` — `initializeWeftBilling(context)`, `attachWeftBillingActivity(activity)`,
  `GooglePlayPurchaseStore`, and `AndroidExternalCheckoutBridge`.
- `iosMain` — `StoreKitPurchaseStore` over the `WeftBillingKit` Swift façade and
  `IosExternalCheckoutBridge`.
- `jvmMain` — `DesktopExternalCheckoutBridge`, `createPurchaseManager`.
- `wasmJsMain` — `WindowExternalCheckoutBridge`, `createPurchaseManager`.
- `iosInterop/WeftBillingKit` — the Objective-C-visible StoreKit 2 façade with its Swift tests.

## Dependencies and hierarchy

This leaf depends on `:weft-core` for its Compose dependencies, and adds Compose runtime, ui,
foundation, and the tooling-preview annotation; `kotlinx-coroutines-core` is an `api` dependency
because the manager exposes `StateFlow`. Android adds `com.android.billingclient:billing`.
iOS imports the `WeftBillingKit` Swift package through `swiftPMDependencies` — the checked-in
package under `iosInterop/WeftBillingKit` during in-repository builds (a `-SNAPSHOT`
`VERSION_NAME`) and `https://github.com/run-spot/Weft.git` at the release tag for release builds —
and the root `Package.swift` catalog carries the same sources for remote consumers. No other
Weft leaf depends on this module. It sits under [the repository guide](../AGENTS.md) and is aligned
by `:weft-bom` in the coordinated release.

## Platform boundaries

- `commonMain` — models, the manager, the mock store, the hosted-checkout contract, callback
  parsing, and the Compose button. No `Context`, `Activity`, StoreKit, DOM, or AWT type appears
  here.
- `androidMain` — one `BillingClient`; product lookup runs both Play product types because Play
  answers only the type a product belongs to. The purchase sheet needs an Activity the app attaches
  weakly; without it a purchase reports `NotConfigured`.
- `iosMain` — `WeftBillingKit` owns StoreKit 2 (`Product.products`, `Product.purchase`,
  `AppStore.sync`, `Transaction.currentEntitlements`, `Transaction.finish`) and answers through
  Objective-C completion handlers; this adapter maps records to the shared models.
- `jvmMain` — `java.awt.Desktop` opens the browser; the app delivers the result through
  `deliverCallback`, typically from a loopback redirect page.
- `wasmJsMain` — `window.open` opens a popup and `deliverReturnUrl` reads a full-page redirect.

## Rules

- Keep the module inside its release gate: publish only with a remote SwiftPM source, and keep the
  root `Package.swift` product current when the façade changes.
- Keep vendor types out of `commonMain`; only a platform source set may import them.
- Never hard-code a store account, product id, vendor key, or checkout endpoint. The app supplies
  its catalog, its product ids, and its server-built checkout URL.
- A purchase result is not an entitlement. The app's server verifies the Play token or the StoreKit
  JWS before granting the product, and the module never treats a client-side record as proof.
- Play does not report consumability or subscription expiry, so the app catalog's
  `PurchaseProductType` decides whether `complete` consumes or acknowledges, and the app server owns
  the subscription end date.
- The mock store must never ship as a release build's only store: set
  `BillingConfig.allowMockFallback = false` when a build has no store, so a missing adapter reports
  `Unsupported` instead of showing an in-memory purchase as success.
- One manager drives one store connection, and one purchase runs at a time; a second call waits
  instead of opening a second vendor sheet.
- A checkout callback is a claim, not a receipt: the hosted path settles only after the app's server
  verifies the payment.
- The purchase button's title and subtitle belong to the button. A screen that shows the product
  name or the price itself turns the matching flag off (`showProductTitle`,
  `showPriceInTitle`) instead of drawing the button's text a second time or hiding it with styling.

## Verification

```bash
./gradlew :weft-billing:compileKotlinJvm :weft-billing:compileKotlinWasmJs :weft-billing:jvmTest
./gradlew :weft-billing:compileKotlinAndroid
./gradlew :weft-billing:linkDebugFrameworkIosArm64 :weft-billing:compileKotlinIosSimulatorArm64
./gradlew :weft-billing:check
./gradlew verify   # root verification, including the BOM and publication metadata
swift test --package-path weft-billing/iosInterop/WeftBillingKit
```

`check` runs the shared tests, the Android host tests, and the publication metadata checks. The iOS
framework link resolves the local Swift package and proves the Swift-to-Kotlin interop on a macOS
host; it does not prove a live purchase, which needs a Play Console or App Store Connect account and
a device.
