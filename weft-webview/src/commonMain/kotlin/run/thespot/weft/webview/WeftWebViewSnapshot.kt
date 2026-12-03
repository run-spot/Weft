package run.thespot.weft.webview

/**
 * Platform state an engine can restore into a new native view.
 *
 * Android captures `WebView.saveState`, iOS captures `WKWebView.interactionState`, and Desktop
 * keeps the address and history position. The payload is opaque: only the engine that produced it
 * reads it, because the platform formats differ.
 *
 * A screen normally does not touch this. The WebView stores the snapshot when a keyed screen leaves
 * composition without a pooled view, and restores it when the same key comes back.
 */
public class WeftWebViewSnapshot internal constructor(
    /** Engine that produced the payload, matched before a restore is attempted. */
    public val platform: String,
    /** Engine-specific bytes; treat as opaque. */
    public val payload: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WeftWebViewSnapshot) return false
        return platform == other.platform && payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int = 31 * platform.hashCode() + payload.contentHashCode()

    override fun toString(): String = "WeftWebViewSnapshot(platform=$platform, bytes=${payload.size})"
}
