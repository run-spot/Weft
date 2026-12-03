# WebView capability

`:weft-webview` puts a web page in a Weft screen using the engine the platform already has. The
capability is deliberately thin: it owns the state a screen observes, a navigator, the event
surface, and the lifetime rules a WebView needs on each platform. It ships no browser.

## Engine matrix

| Target | Engine | Hosting |
| --- | --- | --- |
| Android | `android.webkit.WebView` (Android System WebView) | `AndroidView` |
| iOS | `WKWebView` | `UIKitView` |
| Desktop macOS | `WKWebView` through the AppKit/WebKit C API via JNA | `SwingPanel` + `NSView` subview |
| Desktop Windows | WebView2 through `WebView2Loader.dll` and COM via JNA | `SwingPanel` + child `HWND` |
| Desktop Linux | WebKitGTK (`libwebkit2gtk-4.1`) through GTK3 via JNA | `SwingPanel` + `GtkPlug` |
| Web (browser) | The browser's own frame | `iframe` over the composition |

A host that has none of these engines (an unknown JVM desktop, or a browser that blocks frames)
reports the reason in place of the page instead of failing the composition.

## State and events

```
rememberWeftWebViewState(url, additionalHttpHeaders, key)
  ↓ content
WeftWebView(state, navigator, settings, callbacks, jsBridge)
  ↓ events
lastLoadedUrl, currentUrl, pageTitle, loadingState, isLoading,
canGoBack, canGoForward, errorsForCurrentRequest
```

`WeftWebLoadingState` moves `Initializing → Loading(0f..1f) → Finished`. A new load resets the
errors of the previous request, so `errorsForCurrentRequest` always describes the page on screen.

`WeftWebViewCallbacks` mirrors the Android client classes on every engine:

| Android | Weft |
| --- | --- |
| `onPageStarted` | `onPageStarted(url)` |
| `onPageFinished` | `onPageFinished(url)` |
| `shouldOverrideUrlLoading` | `shouldOverrideUrlLoading(request): Allow \| Cancel \| OpenExternal` |
| `onReceivedError` | `onReceivedError(request, error)` |
| `onReceivedHttpError` | `onReceivedHttpError(request, response)` |
| `onReceivedSslError` | `onReceivedSslError(request, error)` |
| `onProgressChanged` | `onProgressChanged(0..100)` |
| `onReceivedTitle` | `onReceivedTitle(title)` |
| `onJsAlert`/`onJsConfirm`/`onJsPrompt` | same names; return `true` to take over the dialog |
| `onConsoleMessage` | `onConsoleMessage(message)` |
| `onPermissionRequest` | `onPermissionRequest(request, resolve)` |

`OpenExternal` is a decision, never an action: the module cannot know which application owns a
`mailto:`, `tel:`, or app-link address, so the screen opens it.

## Why there is no plugin contribution

`WeftWebView` is a composable with per-screen state, not a capability singleton. A runtime makes
sense for a map engine, a BLE scanner, or a login provider — one instance an app installs once.
A WebView screen owns a native view, a history, and a lifetime, so the module publishes no Koin
`WeftContribution`: the screen calls `rememberWeftWebViewState` and passes the state to
`WeftWebView`. The `weft-core` plugin container is used only as the Compose dependency it already
exposes.

## Keyed pooling
A screen that navigates away and back normally pays for a full reload: scroll position, typed form
values, and page script state are lost. `:weft-webview` keeps the native view instead.

```
state = rememberWeftWebViewState(url, key = "article-42")
```

- Leaving composition with a key detaches the native view and stores it in
  `WeftWebViewPool.shared` (four views, `LRU`).
- Re-entering the same key takes the view out of the pool and attaches it again; nothing reloads.
- The fifth key destroys the oldest view. Its snapshot (`WebView.saveState` on Android,
  `WKWebView.interactionState` on iOS, address and history on Desktop) is kept in a small registry,
  so a later return restores the page instead of starting blank.
- `WeftWebViewPool.shared.evict(key)` releases one view early; `clear()` releases all of them.
  An app calls `clear()` when the user signs out, because a pooled page can still hold their data.

Android memory safety is part of the contract: a pooled `WebView` is created with
`MutableContextWrapper(applicationContext)`, receives the current `Activity` as `baseContext` only
while attached, and gives it back on detach. The JavaScript interface object and the callbacks are
held in a holder that is swapped on attach, so a pooled view keeps no reference to a destroyed
screen.

## Limits

- Desktop hosting needs the platform's native libraries at runtime: `WebKit.framework` (always
  present on macOS), `WebView2Loader.dll` (installed with the Edge WebView2 runtime), and
  `libwebkit2gtk-4.1` (a distribution package on Linux).
- The browser build cannot read back a script result, and a site that forbids framing stays blank.
- File access and mixed content are off by default; each is opt-in per screen in `WeftWebSettings`.
