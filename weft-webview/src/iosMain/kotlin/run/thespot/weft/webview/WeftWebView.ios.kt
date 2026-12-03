package run.thespot.weft.webview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import platform.WebKit.WKWebView

/**
 * iOS implementation of [WeftPlatformWebView] backed by [WKWebView].
 *
 * Keyed screens reuse their native [WKWebView] through [WeftWebViewPool.shared] so scroll position,
 * form input, history, and script state survive navigation without reloading. Leaving composition
 * captures an iOS 15+ `interactionState` snapshot before pooling or destroying the view.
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
        val session = remember { IosWebViewSession() }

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

        UIKitView(
            factory = {
                val dispatcher = WeftWebEventDispatcher(
                    state = state,
                    callbacks = currentCallbacks,
                    settings = currentSettings,
                    jsBridge = currentJsBridge,
                )

                val pooled = state.key?.let { WeftWebViewPool.shared.take(it) }
                val reusedController = pooled?.controller as? IosWebViewController
                val reusedWebView = pooled?.handle as? WKWebView
                val fromPool = reusedController != null && reusedWebView != null && !reusedController.isDestroyed

                val controller = if (fromPool) {
                    reusedWebView.removeFromSuperview()
                    reusedController
                } else {
                    pooled?.destroy()
                    IosWebViewController.create(settings = currentSettings)
                }

                controller.attach(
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
                val controller = session.controller ?: return@UIKitView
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

private class IosWebViewSession {
    var controller: IosWebViewController? = null
    var released: Boolean = false
}
