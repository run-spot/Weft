package run.thespot.weft.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * One purchase button bound to a [PurchaseManager].
 *
 * ```kotlin
 * WeftPurchaseButton(manager = billing, productId = "pro.year") { result ->
 *     if (result is PurchaseResult.Completed) api.verify(result.purchase)
 * }
 * ```
 *
 * The button reads the manager's catalog and state, so it disables itself while a purchase is in
 * flight and says when a product is missing from the store instead of opening a sheet that would
 * fail. It draws only Compose foundation primitives, so it works before a design system is
 * installed; an app that has one may wrap it in its own `Weft*` button.
 *
 * The result callback runs after the store answers. A completed purchase still needs the app's
 * server verification before the app grants anything.
 *
 * @param manager the manager that owns the store connection.
 * @param productId the loaded product this button buys.
 * @param modifier size and placement of the button.
 * @param label the verb shown before the price.
 * @param onResult receives the store outcome, including cancellation and failure.
 */
@Composable
public fun WeftPurchaseButton(
    manager: PurchaseManager,
    productId: String,
    modifier: Modifier = Modifier,
    label: String = "Buy",
    onResult: (PurchaseResult) -> Unit = {},
) {
    val products by manager.products.collectAsState()
    val state by manager.state.collectAsState()
    val scope = rememberCoroutineScope()
    val product = products.firstOrNull { it.id == productId }
    val purchasing = (state as? PurchaseState.Purchasing)?.productId == productId

    WeftPurchaseButtonContent(
        title = if (product == null) "Product unavailable" else "$label · ${product.priceLabel}",
        subtitle = product?.title,
        enabled = product != null && !purchasing,
        busy = purchasing,
        modifier = modifier,
        onClick = {
            if (product == null) return@WeftPurchaseButtonContent
            scope.launch { onResult(manager.purchase(product.id)) }
        },
    )
}

/**
 * The drawn purchase button, without a manager.
 *
 * A screen with its own layout (a paywall card, an in-game store row) can use this surface and
 * decide itself when a purchase starts.
 */
@Composable
internal fun WeftPurchaseButtonContent(
    title: String,
    subtitle: String?,
    enabled: Boolean,
    busy: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val container = if (enabled) Color(0xFF1B6BFF) else Color(0xFFB9C5D6)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(container, RoundedCornerShape(12.dp))
            .border(1.dp, container, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(
                text = if (busy) "Purchasing…" else title,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
            )
            if (subtitle != null) {
                BasicText(
                    text = subtitle,
                    style = TextStyle(
                        color = Color(0xFFE3ECFF),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}

/** Preview of the manager-bound button over the mock store. */
@Preview
@Composable
private fun WeftPurchaseButtonPreview() {
    val manager = remember { MockPurchaseManager(listOf(WeftBillingPreviewCatalog.YearPass)) }
    WeftPurchaseButton(manager = manager, productId = WeftBillingPreviewCatalog.YearPass.id)
}

/** Preview of the button surface in its idle and busy forms. */
@Preview
@Composable
private fun WeftPurchaseButtonContentPreview() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WeftPurchaseButtonContent(
            title = "Buy · ₩12,000",
            subtitle = "One-year pass",
            enabled = true,
            busy = false,
            onClick = {},
        )
        WeftPurchaseButtonContent(
            title = "Buy · ₩12,000",
            subtitle = "One-year pass",
            enabled = false,
            busy = true,
            onClick = {},
        )
    }
}

/** Deterministic products for previews and the module's sample snippets. */
internal object WeftBillingPreviewCatalog {
    internal val YearPass: PurchaseProduct = PurchaseProduct(
        id = "preview.year",
        title = "One-year pass",
        description = "Unlocks every feature for one year.",
        priceLabel = "₩12,000",
        currencyCode = "KRW",
        type = PurchaseProductType.NonConsumable,
    )
}
