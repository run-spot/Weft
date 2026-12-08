# feature-billing - the billing capability tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-billing` module only.

## Role

This module demonstrates `weft-billing`: a store switch between the mock store and the platform
store (Play Billing on Android, StoreKit 2 on iOS), one `WeftPurchaseButton` per catalog product,
the purchase list with `restore()` and `complete()`, and the store's own state. The catalog
(`demo.coins.100`, `demo.pro.year`, `demo.pro.monthly`) is the demo's fixed sample; the vendor
consoles have no such products, so a store-backed manager reports an empty catalog and the page
shows "Product unavailable" rather than a fake success.

## Entry points

- `BillingDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 71`, badge `PAY`.
- `BillingDemoScreen` - store card, product buttons, purchases and restore, ownership notes.
- `BillingDemoKoinModule` - `@Module @ComponentScan @Configuration`.
- `BillingDemoCatalog.kt` - the sample catalog and the product IDs the page asks the store for.

## Dependencies

Depends on `:demo-core` and `run.thespot.weft:weft-billing`. The Android app calls
`initializeWeftBilling(this)` and attaches/detaches the foreground Activity around the composition;
iOS needs no initialization call because `createPurchaseManager` builds the `WeftBillingKit` bridge
itself.

## Rules

- Default to the mock store. It charges nothing and must never be presented as a real purchase path.
- Keep `allowMockFallback = true` in the demo so a store-less build still shows the state machine,
  and keep the on-screen note that a real build turns it off.
- Grant nothing from a `PurchaseResult.Completed`: the page says the app's server verifies the
  receipt (Play purchase token or StoreKit 2 JWS) before the product is delivered.
- The product card draws the name and the price in rows of its own and passes
  `showPriceInTitle = false, showProductTitle = false` to `WeftPurchaseButton`, so the button shows
  its verb alone and no line appears twice. Turning a flag back on means removing the matching row.
- The manager is closed with the composition (`DisposableEffect`), and the catalog is loaded once
  per manager so switching stores does not reuse a closed store connection.
- Keep the `@Preview`; it renders the mock store with its catalog already loaded.

## Verification

```sh
./gradlew -p demo :feature-billing:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
