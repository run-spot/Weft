package run.thespot.weft.webview

import androidx.compose.runtime.Stable

/** One native view kept alive for a key, with the way to release it. */
internal class WeftPooledEntry(
    val key: String,
    val handle: Any,
    val controller: WeftWebViewController,
    val release: () -> Unit,
) {
    fun destroy() {
        runCatching { controller.destroy() }
        runCatching { release() }
    }
}

/**
 * Keeps the native views of keyed screens alive while the screens are elsewhere.
 *
 * A screen that gives its state a [WeftWebViewState.key] does not reload when the user comes back:
 * the platform view keeps scroll position, typed form values, history, and page script state, and is
 * attached again as-is. The pool is an `LRU`: the oldest view is destroyed when a new key would push
 * the pool past [maxEntries].
 *
 * Android views are created against the application context and receive the current `Activity` only
 * while attached, so a pooled view holds no reference to a destroyed screen.
 *
 * @param maxEntries how many native views to keep; four covers a small tab bar without holding a
 *   browser engine for every screen the user has visited.
 */
@Stable
public class WeftWebViewPool(public val maxEntries: Int = DEFAULT_MAX_ENTRIES) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive, was $maxEntries" }
    }

    private val entries = mutableListOf<WeftPooledEntry>()

    /** Number of native views currently kept. */
    public val size: Int
        get() = entries.size

    /** Keys kept, least recently used first. */
    public fun keys(): List<String> = entries.map { it.key }

    /** Destroys the view kept for [key], if there is one. */
    public fun evict(key: String) {
        val entry = entries.firstOrNull { it.key == key } ?: return
        entries.remove(entry)
        entry.destroy()
    }

    /** Destroys every view the pool keeps. */
    public fun clear() {
        val draining = entries.toList()
        entries.clear()
        draining.forEach { it.destroy() }
    }

    internal fun take(key: String): WeftPooledEntry? {
        val entry = entries.firstOrNull { it.key == key } ?: return null
        entries.remove(entry)
        return entry
    }

    internal fun put(entry: WeftPooledEntry) {
        entries.firstOrNull { it.key == entry.key }?.let { replaced ->
            entries.remove(replaced)
            replaced.destroy()
        }
        entries.add(entry)
        while (entries.size > maxEntries) {
            entries.removeAt(0).destroy()
        }
    }

    public companion object {
        /** Views kept when a screen does not name a pool size. */
        public const val DEFAULT_MAX_ENTRIES: Int = 4

        /**
         * The pool every keyed [WeftWebView] uses.
         *
         * One pool serves the whole app so the limit counts native views, not screens. An app that
         * wants a different limit or its own lifetime calls [clear] here and keeps its own
         * [WeftWebView] states without keys where it needs a disposable screen.
         */
        public val shared: WeftWebViewPool = WeftWebViewPool()
    }
}

/**
 * Snapshots kept for keys whose native view was evicted.
 *
 * The pool destroys the oldest view when it is full; the next screen with that key gets a new native
 * view and restores the last snapshot instead of starting from a blank page. The registry is small
 * and bounded: a snapshot is a few kilobytes of platform state, not page content.
 */
internal object WeftWebViewSnapshots {
    private const val MAX_ENTRIES = 8

    private val entries = mutableListOf<Pair<String, WeftWebViewSnapshot>>()

    fun put(key: String, snapshot: WeftWebViewSnapshot) {
        entries.removeAll { it.first == key }
        entries.add(key to snapshot)
        while (entries.size > MAX_ENTRIES) {
            entries.removeAt(0)
        }
    }

    fun peek(key: String): WeftWebViewSnapshot? = entries.firstOrNull { it.first == key }?.second

    fun take(key: String): WeftWebViewSnapshot? {
        val snapshot = peek(key) ?: return null
        entries.removeAll { it.first == key }
        return snapshot
    }

    fun clear() {
        entries.clear()
    }

    fun size(): Int = entries.size
}
