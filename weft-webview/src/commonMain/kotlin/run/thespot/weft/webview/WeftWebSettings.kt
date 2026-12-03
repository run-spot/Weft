package run.thespot.weft.webview

/**
 * Engine settings for one WebView screen.
 *
 * Every default is the safe value an app would choose if it had not thought about the setting:
 * script and storage work because ordinary pages need them, everything that widens what a remote
 * page may reach on the device stays off.
 *
 * The settings are read when the platform view is created. Changing them later recreates the view
 * on Android and Desktop; on iOS and the browser the engine applies what it can to the live view.
 */
public data class WeftWebSettings(
    /** Runs page script and enables the JavaScript bridge. Turning this off disables both. */
    public val javaScriptEnabled: Boolean = true,
    /** Keeps `window.localStorage` and `sessionStorage` between pages of the same origin. */
    public val domStorageEnabled: Boolean = true,
    /** Allows pinch and double-tap zoom gestures. */
    public val supportZoom: Boolean = false,
    /** Lets the page read `file://` addresses. Off: a remote page must not reach local files. */
    public val allowFileAccess: Boolean = false,
    /** Lets the page read `content://` addresses. Off for the same reason. */
    public val allowContentAccess: Boolean = false,
    /**
     * Loads `http` subresources inside an `https` page. Off: the browser treats mixed content as a
     * security boundary, and an app that needs it opts in per screen.
     */
    public val mixedContentAllowed: Boolean = false,
    /** Requires a user gesture before a page starts audio or video. */
    public val mediaPlaybackRequiresUserGesture: Boolean = true,
    /** User agent sent with every request; `null` keeps the platform default. */
    public val userAgent: String? = null,
    /** Android Safe Browsing lookups for navigations. */
    public val safeBrowsingEnabled: Boolean = true,
    /** Lets the page request location permission through [WeftWebViewCallbacks.onPermissionRequest]. */
    public val geolocationEnabled: Boolean = false,
    /** Forwards page console output to [WeftWebViewCallbacks.onConsoleMessage]. */
    public val consoleLoggingEnabled: Boolean = false,
    /** Uses a wide viewport instead of the page's own `meta viewport` (Android only). */
    public val overviewModeEnabled: Boolean = false,
)
