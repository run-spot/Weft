package run.thespot.weft.share

import android.content.Intent
import android.os.Bundle

/**
 * The Android entry point into the deep-link bridge.
 *
 * Call it from the activity that owns the link, after `setIntent` on a new intent, and hand the
 * result to [WeftDeepLinkHandler.handle]. The module reads three places, in this order, so an app
 * does not have to know which one the platform used:
 *
 * 1. `intent.data` — a custom scheme or a verified `https` link the activity's `intent-filter`
 *    matched.
 * 2. the `weft.push.route` extra — what `weft-push` puts on a notification's `PendingIntent`.
 * 3. the `weft.push.data` bundle's `link` key — a payload that carries a full link instead of a
 *    route token.
 */
public object WeftDeepLinkAndroid {
    /** The route extra `weft-push` writes on a notification intent. */
    public const val PUSH_ROUTE_EXTRA: String = "weft.push.route"

    /** The payload extra `weft-push` writes on a notification intent. */
    public const val PUSH_DATA_EXTRA: String = "weft.push.data"

    /** The bundle key inside [PUSH_DATA_EXTRA] that carries a full link. */
    public const val PUSH_LINK_KEY: String = "link"

    /** The link [intent] carries, or `null` when it carries none. */
    public fun linkFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        intent.dataString?.takeIf { it.isNotBlank() }?.let { return it }
        intent.getStringExtra(PUSH_ROUTE_EXTRA)?.takeIf { it.isNotBlank() }?.let { return it }
        val data: Bundle? = intent.getBundleExtra(PUSH_DATA_EXTRA)
        return data?.getString(PUSH_LINK_KEY)?.takeIf { it.isNotBlank() }
    }
}
