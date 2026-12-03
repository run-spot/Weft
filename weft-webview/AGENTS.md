# `:weft-webview` Library

## Role

`weft-webview` shows a web page inside a Weft app with the web engine the operating system already
ships. It is published as `run.thespot.weft:weft-webview` and covers Android `WebView`, iOS
`WKWebView`, Desktop JVM (macOS `WKWebView`, Windows `WebView2`, Linux `WebKitGTK`), and the browser
(`wasmJs`, a frame). A Weft app never packages a browser of its own, so the page gets the platform's
own certificate handling, media support, and security patches.

The module also owns the screen-lifetime behaviour a WebView needs: a screen that names a `key`
keeps its native view in an `LRU` pool while the user is elsewhere, so scroll position, typed form
values, history, and page script state survive a trip to another screen and back. Android views are
created against the application context and receive an `Activity` only while attached, so a pooled
view cannot keep a destroyed screen alive.

## Entry points

- `WeftWebView.kt` — the `@Composable WeftWebView(state, modifier, navigator, settings, callbacks,
  jsBridge, onCreated, onDispose)`, its platform `expect` declaration, and the preview placeholder.
- `WeftWebViewStateFactories.kt` — `rememberWeftWebViewState`, `rememberWeftWebViewStateWithHTMLData`,
  `rememberWeftWebViewNavigatorState`.
- `WeftWebViewState.kt` — `lastLoadedUrl`, `currentUrl`, `pageTitle`, `loadingState`, `isLoading`,
  `canGoBack`, `canGoForward`, `errorsForCurrentRequest`, and the `key` that selects pooling.
- `WeftWebViewNavigator.kt` — `loadUrl`, `loadHtml`, `postUrl`, `reload`, `stopLoading`,
  `navigateBack`, `navigateForward`, `evaluateJavaScript`.
- `WeftWebViewCallbacks.kt` + `WeftWebEvents.kt` — client and chrome events, error and permission
  models, and `WeftNavigationDecision`.
- `WeftWebViewPool.kt` — the shared `LRU` view pool, `evict(key)`, `clear()`, and the snapshot
  registry used when an evicted key comes back.
- `WeftWebJsBridge.kt` — the page-to-app message channel.

## Dependencies and hierarchy

This leaf depends on `:weft-core` (the plugin container and the Compose dependencies it already
exposes) and adds Compose runtime, ui, foundation, and the tooling-preview annotation for its
previews. `jvmMain` adds JNA, the foreign-function bridge that reaches AppKit/WebKit, WebView2, and
GTK; no target adds a browser or an embedded Chromium. No other Weft leaf depends on this module.
It sits under [the repository guide](../AGENTS.md) and is published in the coordinated release and
the BOM.

## Platform boundaries

- `androidMain` — `AndroidView` around `android.webkit.WebView`, with `WebViewClient`,
  `WebChromeClient`, and one `@JavascriptInterface` object per `jsBridge`. Pooled views use
  `MutableContextWrapper(applicationContext)` and swap `baseContext` on attach/detach.
- `iosMain` — `UIKitView` around `WKWebView`, with `WKNavigationDelegate`, `WKUIDelegate`,
  `WKScriptMessageHandler`, and key-value observation of `estimatedProgress`, `title`, `canGoBack`,
  and `canGoForward`. Only Foundation and WebKit are used.
- `jvmMain` — the operating system's own web view hosted in the Compose window through a
  `SwingPanel`: `WKWebView` on macOS, WebView2 on Windows, and WebKitGTK on Linux, reached through
  JNA and each platform's C interface. Nothing that ships a browser is added to the artifact.
- `wasmJsMain` — a `postMessage` frame positioned over the composition; `X-Frame-Options` and CSP
  `frame-ancestors` still apply to the target site.

Loading HTML, fonts, and media is the page's business; the module never injects script into the
page except the bridge call the app asked for.

## Rules

- Keep Android, UIKit, WebKit, Windows, and GTK types out of `commonMain`.
- The navigator refuses `javascript:` addresses before they reach an engine; a screen that wants a
  different policy overrides `shouldOverrideUrlLoading`.
- A pooled view must never hold an `Activity`, `Context`, or screen callback from the composition
  that created it: the Android view is created with the application context, and callbacks go
  through a holder that is replaced on attach.
- Only `OpenExternal` describes another application's scheme; the module never opens it itself.
- `commonMain` tests must not need a web engine: engines are replaced with a recording controller.

## Verification

```bash
./gradlew :weft-webview:compileKotlinJvm :weft-webview:compileKotlinWasmJs :weft-webview:jvmTest
./gradlew :weft-webview:check
./gradlew verify   # root verification, including the BOM and publication metadata
```

The Desktop engine is compiled on every host and exercised on macOS with `:weft-webview:jvmTest`
when a window server session is available; the SSH build session has none, so the macOS bridge test
skips itself there and reports why. See [webview architecture](../docs/architecture/webview.md) for
the engine matrix and the pooling contract.
