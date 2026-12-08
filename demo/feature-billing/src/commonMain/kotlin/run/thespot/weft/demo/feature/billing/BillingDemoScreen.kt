package run.thespot.weft.demo.feature.billing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import run.thespot.weft.billing.BillingConfig
import run.thespot.weft.billing.BillingStoreKind
import run.thespot.weft.billing.MockPurchaseManager
import run.thespot.weft.billing.PurchaseManager
import run.thespot.weft.billing.PurchaseProductType
import run.thespot.weft.billing.PurchaseResult
import run.thespot.weft.billing.PurchaseState
import run.thespot.weft.billing.WeftPurchaseButton
import run.thespot.weft.billing.createPurchaseManager
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftSkeleton
import run.thespot.weft.core.designsystem.WeftStateView
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoChipRow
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
 * What a product kind is called on its price row.
 *
 * The kind is a word beside the price rather than a group heading above the product: the demo lists
 * one product of each kind, so a heading would say the same word twice on neighbouring lines.
 */
private fun PurchaseProductType.describe(): String = when (this) {
    PurchaseProductType.Consumable -> "Consumable"
    PurchaseProductType.NonConsumable -> "One-time purchase"
    PurchaseProductType.AutoRenewableSubscription -> "Subscription"
    PurchaseProductType.NonRenewingSubscription -> "Non-renewing subscription"
    PurchaseProductType.Unknown -> "Unknown kind"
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
            caption = "Mock charges nothing and lives in this process.",
            details = "Store is Play Billing on Android and StoreKit 2 on iOS; it needs a foreground " +
                "Activity and products registered in the vendor console.",
        ) {
            DemoValueRow("store kind", manager.storeKind.describe())
            Spacer(Modifier.height(6.dp))
            DemoValueRow("state", state.describe())
            Spacer(Modifier.height(10.dp))
            DemoChipRow(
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
            details = "The card owns the two text lines — the product name, then the kind with the price at " +
                "the right edge — and the button passes showPriceInTitle = false and " +
                "showProductTitle = false, so each line is drawn once instead of twice.",
        ) {
            // The catalog round trip is the one wait on this page whose outcome has a known shape:
            // three products, each a name, a price row and a button. The pill above already says how
            // many arrived; the skeletons show what is coming instead of an empty card, and the
            // products replace them when the store answers.
            val loadingCatalog = products.isEmpty() && state == PurchaseState.Loading
            if (loadingCatalog) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(demoBillingCatalog.size) {
                        WeftSkeleton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp),
                        )
                    }
                }
            } else {
                demoBillingCatalog.forEach { product ->
                    // The card draws the name and the price itself: one line each, with the price on
                    // the right edge so the three prices can be compared at a glance. The button is
                    // asked for its verb alone — the two flags exist for exactly this screen.
                    WeftText(product.title, role = WeftTextRole.Label)
                    Spacer(Modifier.height(4.dp))
                    // The digits carry the amount's tabular figures and the currency mark beside them
                    // is muted, so ₩1,200 / ₩12,000 / ₩2,500 read as three figures down one edge.
                    DemoValueRow(label = product.type.describe(), value = priceSpans(product.priceLabel))
                    Spacer(Modifier.height(8.dp))
                    WeftPurchaseButton(
                        manager = manager,
                        productId = product.id,
                        modifier = Modifier.fillMaxWidth(),
                        label = "Buy",
                        showPriceInTitle = false,
                        showProductTitle = false,
                        onResult = { result ->
                            lastResult = result.describe()
                            if (result is PurchaseResult.Completed) {
                                session.snackbar.show("Purchased ${result.purchase.productId}")
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                }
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
            // Restore is the card's own network step, so it reports its progress where it sits: the
            // label says it is working and the button stops taking taps until the store answers.
            val restoring = state == PurchaseState.Restoring
            if (purchases.isEmpty()) {
                // The empty list is the card's whole content, so it is drawn as the design system's
                // state rather than as a caption with a button under it. While the store is being
                // asked, the action is gone instead of disabled: a page never offers a second copy
                // of a step that is already running.
                WeftStateView(
                    title = "No purchase recorded yet",
                    body = if (restoring) {
                        "Asking the store for what this account already owns."
                    } else {
                        "Restoring asks the store for what this account already owns."
                    },
                    actionLabel = if (restoring) null else "Restore purchases",
                    onAction = restore,
                )
            } else {
                purchases.forEach { purchase ->
                    // The product and transaction ids stay values of their own, not part of a
                    // button's label: an id is something a reader copies, not a verb.
                    SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DemoValueRow("product", purchase.productId)
                            DemoValueRow("store", purchase.store.name)
                            DemoValueRow("transaction", purchase.transactionId)
                        }
                    }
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
                    text = if (restoring) "Restoring…" else "Restore purchases",
                    onClick = restore,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !restoring,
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

/**
 * One price as spans: the digits strong and the currency mark beside them muted.
 *
 * `₩1,200` is one number a reader compares with the two below it, not a sentence. The digits take the
 * card's strong colour and the row's amount weight (tabular figures come from the role), and the mark
 * stays quiet so it does not break the column.
 */
@Composable
private fun priceSpans(priceLabel: String): AnnotatedString {
    val theme = LocalWeftTheme.current
    val firstDigit = priceLabel.indexOfFirst { it.isDigit() }
    val lastDigit = priceLabel.indexOfLast { it.isDigit() }
    if (firstDigit < 0 || lastDigit < firstDigit) return AnnotatedString(priceLabel)
    return buildAnnotatedString {
        if (firstDigit > 0) {
            withStyle(SpanStyle(color = theme.colors.onSurfaceVariant)) {
                append(priceLabel.substring(0, firstDigit))
            }
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = theme.colors.onSurface)) {
            append(priceLabel.substring(firstDigit, lastDigit + 1))
        }
        if (lastDigit + 1 < priceLabel.length) {
            withStyle(SpanStyle(color = theme.colors.onSurfaceVariant)) {
                append(priceLabel.substring(lastDigit + 1))
            }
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
