package run.thespot.weft.webview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Remembers the state of a screen that loads [url].
 *
 * A new [url], header map, or [key] creates a new state. A keyed state keeps its native view in
 * [WeftWebViewPool.shared] while its screen is elsewhere: returning to the same key re-attaches the
 * page with its scroll position, form input, and history intact.
 *
 * @param url absolute address to load.
 * @param additionalHttpHeaders headers sent with the main request only.
 * @param key identity for view pooling and snapshot restore, or `null` for a screen that is
 *   destroyed when it leaves composition.
 */
@Composable
public fun rememberWeftWebViewState(
    url: String,
    additionalHttpHeaders: Map<String, String> = emptyMap(),
    key: String? = null,
): WeftWebViewState = remember(key, url, additionalHttpHeaders) {
    WeftWebViewState(key, WeftWebContent.Url(url, additionalHttpHeaders))
}

/**
 * Remembers the state of a screen that loads [data] as a document.
 *
 * @param data markup to load.
 * @param baseUrl base address for relative links and same-origin rules.
 * @param mimeType document type, `text/html` by default.
 * @param encoding character encoding of [data].
 * @param key identity for view pooling and snapshot restore, or `null` for a disposable screen.
 */
@Composable
public fun rememberWeftWebViewStateWithHTMLData(
    data: String,
    baseUrl: String? = null,
    mimeType: String = "text/html",
    encoding: String = "utf-8",
    key: String? = null,
): WeftWebViewState = remember(key, data, baseUrl, mimeType, encoding) {
    WeftWebViewState(key, WeftWebContent.Data(data, baseUrl, mimeType, encoding))
}

/**
 * Remembers the state of a screen that starts empty and navigates with a [WeftWebViewNavigator].
 *
 * @param key identity for view pooling and snapshot restore, or `null` for a disposable screen.
 */
@Composable
public fun rememberWeftWebViewNavigatorState(key: String? = null): WeftWebViewState =
    remember(key) { WeftWebViewState(key, WeftWebContent.NavigatorOnly) }
