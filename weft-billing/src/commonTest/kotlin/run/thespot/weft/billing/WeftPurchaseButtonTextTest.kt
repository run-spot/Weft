package run.thespot.weft.billing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val coinPack = PurchaseProduct(
    id = "coins.100",
    title = "100 coins",
    description = "A hundred coins.",
    priceLabel = "₩1,100",
    currencyCode = "KRW",
    type = PurchaseProductType.Consumable,
)

/**
 * The text lines of [WeftPurchaseButton], which the button resolves before it draws anything.
 *
 * The flags exist so a screen that shows the product name and the price in its own rows can keep
 * the button to its verb; the default flags must keep the previous appearance, because an existing
 * call site passes neither of them.
 */
class WeftPurchaseButtonTextTest {
    @Test
    fun defaultFlagsDrawTheVerbThePriceAndTheProductTitle() {
        assertEquals("Buy · ₩1,100", purchaseButtonTitle("Buy", coinPack, showPriceInTitle = true))
        assertEquals("100 coins", purchaseButtonSubtitle(coinPack, showProductTitle = true))
    }

    @Test
    fun aCustomVerbKeepsThePriceAfterAMiddleDot() {
        assertEquals(
            "Unlock · ₩1,100",
            purchaseButtonTitle("Unlock", coinPack, showPriceInTitle = true),
        )
    }

    @Test
    fun hidingThePriceInTitleLeavesTheVerbAlone() {
        assertEquals("Buy", purchaseButtonTitle("Buy", coinPack, showPriceInTitle = false))
    }

    @Test
    fun hidingTheProductTitleLeavesNoSubtitle() {
        assertNull(purchaseButtonSubtitle(coinPack, showProductTitle = false))
    }

    @Test
    fun bothFlagsOffLeaveTheVerbAsTheOnlyLine() {
        assertEquals("Buy", purchaseButtonTitle("Buy", coinPack, showPriceInTitle = false))
        assertNull(purchaseButtonSubtitle(coinPack, showProductTitle = false))
    }

    @Test
    fun aMissingProductSaysUnavailableWhateverTheFlagsAskFor() {
        assertEquals("Product unavailable", purchaseButtonTitle("Buy", null, showPriceInTitle = true))
        assertEquals("Product unavailable", purchaseButtonTitle("Buy", null, showPriceInTitle = false))
        assertNull(purchaseButtonSubtitle(null, showProductTitle = true))
    }
}
