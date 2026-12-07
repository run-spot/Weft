package run.thespot.weft.billing

import java.awt.Desktop
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext

/**
 * The Desktop bridge that opens a checkout in the operating system's browser.
 *
 * Compose Desktop has no embedded browser for a payment page, so the checkout opens where the user
 * can see the address bar and their own password manager. [opener] is injectable so a test can
 * assert the URL without launching a browser.
 *
 * A callback reaches the bridge from the app: `DesktopExternalCheckoutBridge` cannot read the
 * browser's address bar, so an app that runs a local redirect page (a loopback listener) calls
 * [deliverCallback] with the parsed result.
 */
public class DesktopExternalCheckoutBridge(
    private val opener: (String) -> Boolean = ::openInSystemBrowser,
) : ExternalCheckoutBridge {
    private val mutableCallbacks = MutableSharedFlow<ExternalCheckoutCallback>(extraBufferCapacity = 16)

    override val callbacks: Flow<ExternalCheckoutCallback> = mutableCallbacks.asSharedFlow()

    override suspend fun open(url: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { opener(url) }.getOrDefault(false)
    }

    override fun deliverCallback(callback: ExternalCheckoutCallback) {
        mutableCallbacks.tryEmit(callback)
    }
}

/** Desktop checkout bridge backed by the platform browser; the default on the JVM. */
public actual fun defaultExternalCheckoutBridge(): ExternalCheckoutBridge =
    DesktopExternalCheckoutBridge()

/**
 * The Desktop store strategy.
 *
 * A hosted checkout is the only way to take a payment from a Desktop build, so it wins when the
 * app configures one. Otherwise the manager falls back to the mock catalog (development builds) or
 * to an unsupported store that refuses purchases (a release build).
 */
public actual fun createPurchaseManager(config: BillingConfig): PurchaseManager {
    val store: PurchaseStore = when {
        config.webCheckoutProvider != null -> WebCheckoutPurchaseStore(
            catalog = config.catalog,
            provider = config.webCheckoutProvider,
            appAccountToken = config.appAccountToken,
        )
        config.allowMockFallback -> MockPurchaseStore(config.catalog)
        else -> UnsupportedPurchaseStore(
            detail = "Desktop purchases need a WebCheckoutProvider; this build has none.",
        )
    }
    return DefaultPurchaseManager(store, config.appAccountToken)
}

private fun openInSystemBrowser(url: String): Boolean {
    if (!Desktop.isDesktopSupported()) return false
    val desktop = Desktop.getDesktop()
    if (!desktop.isSupported(Desktop.Action.BROWSE)) return false
    desktop.browse(URI(url))
    return true
}
