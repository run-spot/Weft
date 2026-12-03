package run.thespot.weft.webview

/**
 * What a [WeftWebViewState] shows when its platform view is first attached.
 *
 * A screen usually starts from a [Url]. [Data] loads markup the app already has, and
 * [NavigatorOnly] starts empty for a screen that navigates through a [WeftWebViewNavigator].
 */
public sealed interface WeftWebContent {
    /**
     * Loads [url].
     *
     * @param url absolute `http`, `https`, `about`, `data`, or `file` address the platform web view
     *   accepts; anything else is rejected by [WeftWebViewNavigator] before it reaches the engine.
     * @param additionalHttpHeaders extra headers sent with the main request only, never with
     *   subresources. Use them for an `Authorization` or `Accept-Language` the site expects.
     */
    public data class Url(
        public val url: String,
        public val additionalHttpHeaders: Map<String, String> = emptyMap(),
    ) : WeftWebContent

    /**
     * Loads [html] as a document.
     *
     * @param baseUrl base address for relative links and for the same-origin rules the page sees.
     * @param mimeType document type; `text/html` unless the caller supplies generated markup of
     *   another kind.
     * @param encoding character encoding of [html].
     */
    public data class Data(
        public val html: String,
        public val baseUrl: String? = null,
        public val mimeType: String = "text/html",
        public val encoding: String = "utf-8",
    ) : WeftWebContent

    /** Never loads anything on attach; the caller drives the view with a navigator. */
    public data object NavigatorOnly : WeftWebContent
}
