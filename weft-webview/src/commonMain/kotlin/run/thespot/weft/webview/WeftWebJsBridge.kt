package run.thespot.weft.webview

/**
 * A page-to-app message channel.
 *
 * The app names the channel and receives the text a page posts to it. The engine exposes exactly
 * this one channel per screen:
 *
 * - Android injects a single `@JavascriptInterface` object under [name] with a `postMessage`
 *   method, guarded so the object is only registered while [WeftWebSettings.javaScriptEnabled].
 * - iOS registers a `WKScriptMessageHandler` under [name], so a page posts with
 *   `window.webkit.messageHandlers.<name>.postMessage(text)`.
 * - The browser build forwards `window.postMessage` from the frame under [name].
 *
 * The payload is the page's own string. An app that expects JSON parses it and must treat it as
 * untrusted input: it is remote content, not a trusted command.
 *
 * @param name channel name, a JavaScript identifier the page uses to reach the handler.
 * @param onMessage receives the posted text.
 */
public class WeftWebJsBridge(
    public val name: String,
    public val onMessage: (String) -> Unit,
) {
    init {
        require(NAME.matches(name)) {
            "the JavaScript bridge name must be an identifier ([A-Za-z_][A-Za-z0-9_]*), was \"$name\""
        }
    }

    private companion object {
        private val NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")
    }
}
