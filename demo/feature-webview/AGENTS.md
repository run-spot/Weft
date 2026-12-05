# feature-webview - the web-view tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-webview` module only.

## Role

This module proves `weft-webview` against a real page. It hosts `WeftWebView` on
`https://www.google.com` in the page's fixed viewport, drives the navigator (load, reload, stop, back,
forward), loads a generated HTML document, evaluates two JavaScript expressions and one
`console.log`, and prints every callback the engine reports: page started, page finished, title,
progress, HTTP errors, and console messages. The status card reads the observable
`WeftWebViewState` (current URL, title, loading state, history flags, HTTP errors), so the page shows
what the engine actually did rather than a screen's own guess.

## Entry points

- `WebViewDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 20`.
- `WebViewDemoScreen` - state, navigator, callbacks, and the tour.
- `WebViewDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` for the contract, the frame, and the session, and on
`run.thespot.weft:weft-webview` for the engine. The WebView module itself needs no plugin install;
the app shell owns the runtime.

## Rules

- The view takes the page's viewport. Pass it through `DemoPage(viewport = ...)` as a
  `fillMaxSize()` `WeftSurface`; a fixed height inside the scrolling column makes the engine swallow
  the page's own scroll gesture and never adapts to a small or rotated screen.
- Callback log entries are strings remembered in composition; do not touch Koin from a callback.
- The page loads over the network: keep the INTERNET permission in the Android manifest and never
  log a URL with a token in it.
- Keep the `@Preview`; a preview draws the module's own placeholder because it has no engine.

## Verification

```sh
./gradlew -p demo :feature-webview:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
