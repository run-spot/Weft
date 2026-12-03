package run.thespot.weft.webview

import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Android implementation of [WeftPlatformWebView] backed by [android.webkit.WebView].
 *
 * Keyed screens reuse their native [WebView] through [WeftWebViewPool.shared] so scroll position,
 * form input, history, and script state survive navigation without reloading. Views are always
 * created against a [android.content.MutableContextWrapper] wrapping the application context and
 * receive the host `Activity` only while attached.
 */
@Composable
internal actual fun WeftPlatformWebView(
    state: WeftWebViewState,
    navigator: WeftWebViewNavigator,
    settings: WeftWebSettings,
    callbacks: WeftWebViewCallbacks,
    jsBridge: WeftWebJsBridge?,
    modifier: Modifier,
    onCreated: (WeftWebViewController) -> Unit,
    onDispose: () -> Unit,
) {
    // Navigator is already bound to `state` by WeftWebView; keep it referenced for parity.
    @Suppress("UNUSED_EXPRESSION")
    navigator

    val currentCallbacks by rememberUpdatedState(callbacks)
    val currentJsBridge by rememberUpdatedState(jsBridge)
    val currentSettings by rememberUpdatedState(settings)
    val currentOnCreated by rememberUpdatedState(onCreated)
    val currentOnDispose by rememberUpdatedState(onDispose)

    key(state) {
        val session = remember { AndroidWebViewSession() }

        fun releaseSession() {
            if (session.released) return
            session.released = true
            val controller = session.controller ?: return
            session.controller = null

            state.captureSnapshot(controller)
            state.detachController(controller)

            val poolKey = state.key
            if (poolKey != null) {
                controller.detach()
                WeftWebViewPool.shared.put(
                    WeftPooledEntry(
                        key = poolKey,
                        handle = controller.webView,
                        controller = controller,
                        release = {},
                    ),
                )
            } else {
                controller.detach()
                controller.destroy()
            }
        }

        AndroidView(
            factory = { factoryContext ->
                val dispatcher = WeftWebEventDispatcher(
                    state = state,
                    callbacks = currentCallbacks,
                    settings = currentSettings,
                    jsBridge = currentJsBridge,
                )

                val pooled = state.key?.let { WeftWebViewPool.shared.take(it) }
                val reusedController = pooled?.controller as? AndroidWebViewController
                val reusedWebView = pooled?.handle as? WebView
                val fromPool = reusedController != null && reusedWebView != null && !reusedController.isDestroyed

                val controller = if (fromPool) {
                    (reusedWebView.parent as? ViewGroup)?.removeView(reusedWebView)
                    reusedController
                } else {
                    pooled?.destroy()
                    AndroidWebViewController.create(
                        context = factoryContext,
                        settings = currentSettings,
                    )
                }

                controller.attach(
                    compositionContext = factoryContext,
                    dispatcher = dispatcher,
                    settings = currentSettings,
                    jsBridge = currentJsBridge,
                )
                session.controller = controller
                session.released = false

                state.attachController(controller)

                if (fromPool) {
                    controller.syncStateTo(state)
                } else {
                    val restored = state.pendingSnapshot()?.let { snapshot ->
                        if (controller.restoreSnapshot(snapshot)) {
                            state.clearSnapshot()
                            true
                        } else {
                            false
                        }
                    } ?: false
                    if (!restored) {
                        state.initialLoad()?.let { state.dispatch(it) }
                    }
                }

                controller.webView
            },
            modifier = modifier,
            update = { _ ->
                val controller = session.controller ?: return@AndroidView
                val dispatcher = WeftWebEventDispatcher(
                    state = state,
                    callbacks = currentCallbacks,
                    settings = currentSettings,
                    jsBridge = currentJsBridge,
                )
                controller.updateBinding(
                    dispatcher = dispatcher,
                    settings = currentSettings,
                    jsBridge = currentJsBridge,
                )
            },
            onRelease = { _ ->
                releaseSession()
            },
        )

        DisposableEffect(state) {
            session.controller?.let { currentOnCreated(it) }
            onDispose {
                releaseSession()
                currentOnDispose()
            }
        }
    }
}

private class AndroidWebViewSession {
    var controller: AndroidWebViewController? = null
    var released: Boolean = false
}
