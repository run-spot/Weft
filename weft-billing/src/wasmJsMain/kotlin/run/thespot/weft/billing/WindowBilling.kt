@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package run.thespot.weft.billing

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * The Web bridge that opens a checkout in a popup window.
 *
 * A popup keeps the Compose page alive so the session can poll the app's server and receive the
 * result, and it shows the vendor's own address bar. When the browser blocks the popup, [open]
 * returns `false` and the session reports [PurchaseFailureReason.NotConfigured] instead of leaving
 * a purchase in flight.
 *
 * A page that posts the checkout result back with `window.opener.postMessage` reaches the bridge
 * through [deliverCallback]; [deliverReturnUrl] reads a current-page redirect instead.
 */
public class WindowExternalCheckoutBridge : ExternalCheckoutBridge {
    private val mutableCallbacks = MutableSharedFlow<ExternalCheckoutCallback>(extraBufferCapacity = 16)

    override val callbacks: Flow<ExternalCheckoutCallback> = mutableCallbacks.asSharedFlow()

    override suspend fun open(url: String): Boolean = openPopup(url)

    override fun deliverCallback(callback: ExternalCheckoutCallback) {
        mutableCallbacks.tryEmit(callback)
    }

    /**
     * Reads the current page's URL as a checkout return URL and delivers it.
     *
     * Call it when the page loads after a full-page redirect, for example from the composable that
     * hosts the store screen. Returns whether a checkout result was found and delivered.
     */
    public fun deliverReturnUrl(): Boolean {
        val url = currentLocation()
        if (!url.contains("weft_checkout") && !url.contains("status=") &&
            !url.contains("paymentKey") && !url.contains("imp_uid") &&
            !url.contains("session_id") && !url.contains("order_id") &&
            !url.contains("orderId")
        ) {
            return false
        }
        mutableCallbacks.tryEmit(parseCheckoutCallback(url))
        return true
    }
}

/** Web checkout bridge backed by `window.open`; the default in a browser build. */
public actual fun defaultExternalCheckoutBridge(): ExternalCheckoutBridge =
    WindowExternalCheckoutBridge()

/** The Web store strategy: a hosted checkout when configured, otherwise the mock catalog. */
public actual fun createPurchaseManager(config: BillingConfig): PurchaseManager {
    val store: PurchaseStore = when {
        config.webCheckoutProvider != null -> WebCheckoutPurchaseStore(
            catalog = config.catalog,
            provider = config.webCheckoutProvider,
            appAccountToken = config.appAccountToken,
        )
        config.allowMockFallback -> MockPurchaseStore(config.catalog)
        else -> UnsupportedPurchaseStore(
            detail = "Web purchases need a WebCheckoutProvider; this build has none.",
        )
    }
    return DefaultPurchaseManager(store, config.appAccountToken)
}

private fun openPopup(url: String): Boolean = js(
    """(function () {
        var popup = window.open(url, 'weft-checkout', 'popup=yes,width=480,height=720');
        return popup !== null && typeof popup !== 'undefined';
    })()""",
)

private fun currentLocation(): String = js("window.location.href")
