package run.thespot.weft.demo.feature.billing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import run.thespot.weft.billing.BillingConfig
import run.thespot.weft.billing.BillingStoreKind
import run.thespot.weft.billing.MockPurchaseManager
import run.thespot.weft.billing.PurchaseManager
import run.thespot.weft.billing.PurchaseResult
import run.thespot.weft.billing.PurchaseState
import run.thespot.weft.billing.WeftPurchaseButton
import run.thespot.weft.billing.createPurchaseManager
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoEmptyState
import run.thespot.weft.demo.core.DemoOptionRow
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow

/** Which store the billing page drives. */
private enum class DemoStoreChoice(val label: String) {
    /** An in-memory store that charges nothing. */
    Mock("Mock"),

    /** The platform store: Play Billing on Android, StoreKit 2 on iOS. */
    Store("Store"),
}

/**
 * The billing tour.
 *
 * The page starts on the mock store, which needs no account and charges nothing, and can switch to
 * the platform store. There it shows what the store actually reports: with no products registered in
 * Play Console or App Store Connect the catalog is empty and every `WeftPurchaseButton` says
 * "Product unavailable" instead of pretending a purchase worked. The library never verifies a
 * receipt; the panel says so, because granting a product is the app server's job.
 */
@Composable
internal fun BillingDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    var choice by remember { mutableStateOf(DemoStoreChoice.Mock) }
    val manager = remember(choice) { createDemoPurchaseManager(choice) }
    DisposableEffect(manager) {
        onDispose { manager.close() }
    }

    LaunchedEffect(manager) {
        runCatching { manager.loadProducts(demoBillingProductIds) }
    }

    val products by manager.products.collectAsState()
    val purchases by manager.purchases.collectAsState()
    val state by manager.state.collectAsState()
    val scope = rememberCoroutineScope()
    var lastResult by remember(manager) { mutableStateOf<String?>(null) }

    DemoPage(
        title = "Billing",
        subtitle = "weft-billing over the platform store, with a mock store that charges nothing.",
        onBack = onBack,
    ) {
        DemoCard(
            title = "Store",
            caption = "Mock charges nothing and lives in this process. Store is Play Billing on " +
                "Android and StoreKit 2 on iOS; it needs a foreground Activity and products " +
                "registered in the vendor console.",
        ) {
            DemoValueRow("store kind", manager.storeKind.describe())
            Spacer(Modifier.height(6.dp))
            DemoValueRow("state", state.describe())
            Spacer(Modifier.height(10.dp))
            DemoOptionRow(
                label = "choose the store",
                options = DemoStoreChoice.entries,
                selected = choice,
                optionLabel = { it.label },
                onSelect = { choice = it },
            )
            Spacer(Modifier.height(10.dp))
            DemoPill(
                label = "${products.size} of ${demoBillingCatalog.size} products loaded",
                tone = if (products.isEmpty()) DemoTone.Notice else DemoTone.Success,
            )
        }

        DemoCard(
            title = "Products",
            caption = "Each button reads the catalog and disables itself while its own purchase is in flight.",
        ) {
            demoBillingCatalog.forEach { product ->
                // Two lines instead of one dot-joined sentence: the title names the product and the
                // second line puts the type and the price at opposite edges, so the three prices in
                // this card line up on one edge and can be compared at a glance.
                WeftText(product.title, role = WeftTextRole.Label)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WeftText(product.type.name, role = WeftTextRole.Caption)
                    WeftText(
                        text = product.priceLabel,
                        role = WeftTextRole.Label,
                        textAlign = TextAlign.End,
                    )
                }
                Spacer(Modifier.height(8.dp))
                WeftPurchaseButton(
                    manager = manager,
                    productId = product.id,
                    modifier = Modifier.fillMaxWidth(),
                    label = "Buy",
                    onResult = { result ->
                        lastResult = result.describe()
                        if (result is PurchaseResult.Completed) {
                            session.snackbar.show("Purchased ${result.purchase.productId}")
                        }
                    },
                )
                Spacer(Modifier.height(12.dp))
            }
            lastResult?.let { text ->
                WeftText(text, role = WeftTextRole.Caption)
            }
        }

        DemoCard(
            title = "Purchases and restore",
            caption = "A consumable leaves the list once the app completes it; a non-consumable or " +
                "subscription stays as an entitlement.",
        ) {
            val restore: () -> Unit = {
                scope.launch {
                    runCatching { manager.restore() }
                        .onSuccess { restored ->
                            lastResult = "restored ${restored.size} purchase(s)"
                        }
                        .onFailure { lastResult = "restore failed · ${it.message}" }
                }
            }
            if (purchases.isEmpty()) {
                DemoEmptyState(
                    text = "No purchase recorded yet. Restoring asks the store for what this account " +
                        "already owns.",
                    actionLabel = "Restore purchases",
                    onAction = restore,
                )
            } else {
                purchases.forEach { purchase ->
                    // The product and transaction ids stay values of their own, not part of a
                    // button's label: an id is something a reader copies, not a verb.
                    DemoValueRow("product", purchase.productId)
                    Spacer(Modifier.height(4.dp))
                    DemoValueRow("store", purchase.store.name)
                    Spacer(Modifier.height(4.dp))
                    DemoValueRow("transaction", purchase.transactionId)
                    Spacer(Modifier.height(8.dp))
                    WeftButton(
                        text = "Complete purchase",
                        onClick = {
                            scope.launch {
                                runCatching { manager.complete(purchase) }
                                    .onSuccess { lastResult = "completed ${purchase.productId}" }
                                    .onFailure { lastResult = "complete failed · ${it.message}" }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        variant = WeftButtonVariant.Secondary,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                WeftButton(
                    text = "Restore purchases",
                    onClick = restore,
                    modifier = Modifier.fillMaxWidth(),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            DemoValueRow("consumable", "complete after the app grants it")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("non-consumable", "an entitlement that stays")
        }

        DemoCard(
            title = "What the app owns",
            caption = "The library moves the store's record; it does not grant anything.",
        ) {
            WeftText(
                text = "A completed purchase carries the Play purchase token or the StoreKit 2 " +
                    "signed transaction. Verify it on the app's server before granting the " +
                    "product, and complete the purchase only after the product is delivered.",
                role = WeftTextRole.Caption,
            )
            Spacer(Modifier.height(8.dp))
            WeftText(
                text = "This demo's product IDs are sample values. With no products registered in " +
                    "Play Console or App Store Connect, the store catalog is empty and this is " +
                    "shown as \"Product unavailable\" rather than a fake success.",
                role = WeftTextRole.Caption,
            )
        }
    }
}

/** Creates the manager for [choice]; the mock is the same catalog without a store round trip. */
private fun createDemoPurchaseManager(choice: DemoStoreChoice): PurchaseManager = when (choice) {
    DemoStoreChoice.Mock -> MockPurchaseManager(catalog = demoBillingCatalog)
    DemoStoreChoice.Store -> createPurchaseManager(
        BillingConfig(
            catalog = demoBillingCatalog,
            // The demo has no web checkout, so a store-less build falls back to the mock instead of
            // reporting every purchase as unsupported.
            allowMockFallback = true,
        ),
    )
}

private fun BillingStoreKind.describe(): String = when (this) {
    BillingStoreKind.GooglePlay -> "Google Play Billing"
    BillingStoreKind.AppleAppStore -> "Apple App Store (StoreKit 2)"
    BillingStoreKind.WebCheckout -> "Hosted web checkout"
    BillingStoreKind.Mock -> "Mock (charges nothing)"
    BillingStoreKind.Unsupported -> "Unsupported on this runtime"
}

private fun PurchaseState.describe(): String = when (this) {
    PurchaseState.Idle -> "idle"
    PurchaseState.Loading -> "loading catalog"
    is PurchaseState.Ready -> "ready · ${products.size} product(s)"
    is PurchaseState.Purchasing -> "purchasing $productId"
    PurchaseState.Restoring -> "restoring"
    is PurchaseState.Failed -> "failed · ${failure.reason.name}"
}

private fun PurchaseResult.describe(): String = when (this) {
    is PurchaseResult.Completed -> "completed ${purchase.productId} · ${purchase.transactionId}"
    PurchaseResult.Pending -> "pending"
    PurchaseResult.Cancelled -> "cancelled · nothing was charged"
    is PurchaseResult.Failed -> "failed · ${exception.reason.name}"
}

@Preview
@Composable
private fun BillingDemoScreenPreview() {
    DemoPreview {
        BillingDemoScreen(session = remember { DemoSession() }, onBack = {})
    }
}
