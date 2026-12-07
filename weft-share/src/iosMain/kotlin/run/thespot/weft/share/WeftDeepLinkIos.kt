package run.thespot.weft.share

import platform.Foundation.NSURL
import platform.Foundation.NSUserActivity
import platform.Foundation.NSUserActivityTypeBrowsingWeb

/**
 * The iOS entry points into the deep-link bridge.
 *
 * An app hands the module the URL or the user activity the system delivered and passes the returned
 * string to [WeftDeepLinkHandler.handle]; the app keeps the `CFBundleURLTypes` and
 * `com.apple.developer.associated-domains` declarations, because a library cannot claim a scheme or a
 * domain on an app's behalf.
 *
 * ```swift
 * // SwiftUI
 * .onOpenURL { url in handler.handle(WeftDeepLinkIos.shared.linkFrom(url: url)) }
 * .onContinueUserActivity(NSUserActivityTypeBrowsingWeb) { activity in
 *     handler.handle(WeftDeepLinkIos.shared.linkFrom(userActivity: activity))
 * }
 * ```
 */
public object WeftDeepLinkIos {
    /** The route key `weft-push` writes into a notification's `userInfo`. */
    public const val PUSH_ROUTE_KEY: String = "weft.route"

    /** A plain route key some backends send instead of [PUSH_ROUTE_KEY]. */
    public const val ROUTE_KEY: String = "route"

    /** The link a custom-scheme or universal-link URL carries. */
    public fun linkFrom(url: NSURL?): String? = url?.absoluteString?.takeIf { it.isNotBlank() }

    /**
     * The link a browsing user activity carries.
     *
     * Only `NSUserActivityTypeBrowsingWeb` activities come from a link; anything else (a hand-off, a
     * Siri suggestion) has no URL and is ignored rather than read as a route.
     */
    public fun linkFrom(userActivity: NSUserActivity?): String? {
        if (userActivity == null) return null
        if (userActivity.activityType != NSUserActivityTypeBrowsingWeb) return null
        return userActivity.webpageURL?.absoluteString?.takeIf { it.isNotBlank() }
    }

    /** The route a notification's `userInfo` carries, in either key a backend uses. */
    public fun linkFromPush(userInfo: Map<Any?, *>): String? {
        val route = userInfo[PUSH_ROUTE_KEY] as? String ?: userInfo[ROUTE_KEY] as? String
        return route?.takeIf { it.isNotBlank() }
    }
}
