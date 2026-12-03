package run.thespot.weft.webview

/** A navigation or subresource the web engine is about to request. */
public data class WeftWebResourceRequest(
    /** The absolute address the engine is about to request. */
    public val url: String,
    /** Whether this request replaces the page itself rather than a subresource of it. */
    public val isForMainFrame: Boolean = true,
    /** HTTP method the engine will use, upper case. */
    public val method: String = "GET",
    /** Headers the engine added to the request: `Referer`, `Accept`, form content type, and so on. */
    public val additionalHttpHeaders: Map<String, String> = emptyMap(),
    /** Whether the engine reached this address through a redirect from the previous one. */
    public val isRedirect: Boolean = false,
)

/** What a screen decides for a navigation offered to [WeftWebViewCallbacks.shouldOverrideUrlLoading]. */
public enum class WeftNavigationDecision {
    /** Load the address in this web view. */
    Allow,

    /** Drop the navigation; the page stays where it was. */
    Cancel,

    /**
     * Drop it here and let the app open it in the system browser or the app that owns the scheme.
     *
     * The web view never opens the address itself: a `mailto:`, `tel:`, or app-link address
     * belongs to another application, and a Weft screen cannot know which one the user wants.
     * Handle [WeftWebViewCallbacks.shouldOverrideUrlLoading] and return this value, then open the
     * address with the platform's own API.
     */
    OpenExternal,
}

/** How a failed request failed. */
public enum class WeftWebErrorCategory {
    /** The host could not be reached, the connection dropped, or DNS failed. */
    Network,

    /** The request timed out. */
    Timeout,

    /** The server answered with a status the page cannot render. */
    Http,

    /** The certificate chain was rejected. */
    Ssl,

    /** The engine reported a failure that fits none of the above. */
    Unknown,
}

/**
 * A request failure reported through [WeftWebViewCallbacks.onReceivedError].
 *
 * @param description engine text for the user; it is diagnostic, not localized.
 * @param errorCode engine-specific code kept for logs.
 */
public data class WeftWebError(
    public val description: String,
    public val errorCode: Int = 0,
    public val category: WeftWebErrorCategory = WeftWebErrorCategory.Unknown,
    public val failingUrl: String? = null,
)

/** An HTTP error response reported through [WeftWebViewCallbacks.onReceivedHttpError]. */
public data class WeftWebHttpResponse(
    public val statusCode: Int,
    public val description: String,
    public val url: String? = null,
)

/** A certificate failure reported through [WeftWebViewCallbacks.onReceivedSslError]. */
public data class WeftWebSslError(
    public val description: String,
    public val failingUrl: String? = null,
)

/** Severity of a page console line. */
public enum class WeftWebConsoleLevel {
    /** `console.debug`. */
    Debug,

    /** `console.log`. */
    Log,

    /** `console.info`. */
    Info,

    /** `console.warn`. */
    Warning,

    /** `console.error` or an uncaught page exception. */
    Error,
}

/** One page console line reported through [WeftWebViewCallbacks.onConsoleMessage]. */
public data class WeftWebConsoleMessage(
    public val level: WeftWebConsoleLevel,
    public val message: String,
    public val sourceId: String? = null,
    public val lineNumber: Int = 0,
)

/** A resource a page asked the app to grant, offered by [WeftWebViewCallbacks.onPermissionRequest]. */
public sealed interface WeftWebPermissionRequest {
    /** Origin the request came from, or `null` when the engine does not report one. */
    public val origin: String?

    /** Camera or microphone stream requested by `getUserMedia`. */
    public data class Media(
        override val origin: String?,
        public val audio: Boolean,
        public val video: Boolean,
    ) : WeftWebPermissionRequest

    /** Geolocation requested by `navigator.geolocation`, with [WeftWebSettings.geolocationEnabled]. */
    public data class GeoLocation(override val origin: String?) : WeftWebPermissionRequest

    /** Any other resource the platform names, such as Android's protected media identifiers. */
    public data class Other(
        override val origin: String?,
        public val resource: String,
    ) : WeftWebPermissionRequest
}

/** Answer to [WeftWebPermissionRequest]; anything the app does not answer stays denied. */
public enum class WeftWebPermissionDecision {
    /** Grant the request for this page. */
    Allow,

    /** Refuse the request; the page sees the browser's denial. */
    Deny,
}
