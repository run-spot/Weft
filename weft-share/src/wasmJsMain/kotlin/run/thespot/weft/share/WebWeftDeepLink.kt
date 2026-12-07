@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.share

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/**
 * A running browser deep-link subscription.
 *
 * The page delivers links in two ways and both arrive here: the document's own URL when the app is
 * loaded from a link, and the `popstate` the History API fires when the app pushes a route. A static
 * host serves the app's shell for a deep path, which the app configures; the module only reads what
 * the browser reports.
 */
public class WeftDeepLinkWebHandle internal constructor() {
    /**
     * The links this page delivered, starting with the URL the app loaded from.
     *
     * The first emission is the current location, so a cold start resolves its link the same way a
     * warm one does; later emissions are the `popstate` URLs.
     */
    public fun next(): Flow<String> = flow {
        val initial = current()
        if (initial.isNotEmpty()) emit(initial)
        while (currentCoroutineContext().isActive) {
            val route = webDeepLinkPopRoute()
            if (route.isNotEmpty()) emit(route)
            delay(POLL_MILLIS)
        }
    }

    /** The URL the page is on now, or an empty string outside a browser. */
    public fun current(): String = webDeepLinkCurrent()
}

/**
 * The Web entry point into the deep-link bridge.
 *
 * ```kotlin
 * val handle = WeftDeepLinkWeb.install()
 * LaunchedEffect(handle) { handle.next().collect { handler.handle(it) } }
 * ```
 */
public object WeftDeepLinkWeb {
    /** Installs the page runtime and returns a handle that reports the links the page receives. */
    public fun install(): WeftDeepLinkWebHandle {
        installWebDeepLinkRuntime()
        return WeftDeepLinkWebHandle()
    }
}

private const val POLL_MILLIS: Long = 200L

/** Installs the page's deep-link runtime once per document. */
internal fun installWebDeepLinkRuntime(): Unit = js(
    """{
        if (globalThis.__weftDeepLink) return;
        var inbox = [];
        var current = String(location.href);
        window.addEventListener('popstate', function () {
            current = String(location.href);
            inbox.push(current);
        });
        globalThis.__weftDeepLink = {
            current: function () { return current; },
            pop: function () { return inbox.length ? String(inbox.shift()) : ''; }
        };
    }""",
)

/** The URL the page is on now. */
internal fun webDeepLinkCurrent(): String =
    js("globalThis.__weftDeepLink ? globalThis.__weftDeepLink.current() : ''")

/** The oldest unconsumed `popstate` URL, or an empty string. */
internal fun webDeepLinkPopRoute(): String =
    js("globalThis.__weftDeepLink ? globalThis.__weftDeepLink.pop() : ''")
