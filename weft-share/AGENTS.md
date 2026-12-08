# `:weft-share` Library

## Role

`weft-share` gives a Weft app the two directions of one boundary: content leaving through the system
share sheet, and links coming back in as navigation. It is published as
`run.thespot.weft:weft-share` and covers the Android chooser (`Intent.ACTION_SEND` through the
module's own `FileProvider`), the iOS `UIActivityViewController`, the AWT clipboard on Desktop, and
`navigator.share` on the Web; on the way in it parses a link, matches it against the patterns features
declare, runs the app's guards, and applies the route to `WeftNavController`.

The module owns the platform presentation and the link grammar, not the app's routes: a feature
declares a `WeftDeepLink` beside its `WeftNavEntry` and the app collects them. It contributes no
`WeftPlugin`; a share sheet is a screen-scoped launcher, exactly as `:weft-media` owns a picker
without a plugin.

## Entry points

- `WeftShareContent.kt` — `WeftShareContent` (`Text`, `Link`, `File`, `Files`), `WeftShareFile`, the
  request with its subject, preview title, chooser title, and excluded target kinds, and
  `WeftShareTargetKind`.
- `WeftShareResult.kt` — `WeftShareResult` (`Completed`, `HandedOff`, `Cancelled`,
  `CopiedToClipboard`, `Unavailable`, `Failed`), `WeftShareClipboardField`, `WeftShareFailure`, and
  `WeftShareFailureReason`.
- `WeftShareState.kt` — `WeftShareState`, `WeftShareCapability`, and the shared session machine behind
  every launcher.
- `WeftShareLauncher.kt` — `WeftShareLauncher`, `rememberWeftShareSheet`, and the unsupported launcher.
- `WeftLink.kt` — `WeftLink`, `WeftLinkFailure`, `WeftLinkException`, and the RFC 3986 subset parser.
- `WeftLinkPattern.kt` — `WeftLinkPattern`, `WeftLinkSegment`, `WeftLinkParameterType`, and
  `WeftLinkParameters`.
- `WeftDeepLink.kt` — `WeftDeepLink`, `WeftDeepLinkMode`, `weftDeepLink`, and `WeftDeepLinkEntry`.
- `WeftDeepLinkResolver.kt` — `WeftDeepLinkConfig`, `WeftDeepLinkResolution`, the miss and failure
  enums, and `WeftDeepLinkResolver` with `resolvePushRoute`.
- `WeftDeepLinkHandler.kt` — `WeftDeepLinkGuard` and its decisions, `WeftDeepLinkState`,
  `WeftDeepLinkHandler`, and `rememberWeftDeepLinkHandler`.
- `androidMain` — `AndroidWeftShareLauncher` (chooser, chosen-component relay, cache files),
  `WeftShareFileProvider` (the module's own `FileProvider`, so its authority can share an app with
  another module's provider), `WeftDeepLinkAndroid.linkFromIntent`, `src/androidMain/AndroidManifest.xml`
  with the share `FileProvider`, and `res/xml/weft_share_file_paths.xml`.
- `iosMain` — `IosWeftShareLauncher` (`UIActivityViewController` with the popover source set and the
  completion handler), `WeftDeepLinkIos` (`linkFrom(url:)`, `linkFrom(userActivity:)`,
  `linkFromPush(userInfo:)`), and the presenter lookup.
- `jvmMain` — `DesktopWeftShareLauncher` (clipboard) and `WeftDeepLinkDesktop.linkFrom(args)`.
- `wasmJsMain` — `WebWeftShareLauncher` over the `globalThis.__weftShare` runtime and
  `WeftDeepLinkWeb.install()` over `globalThis.__weftDeepLink`.

## Dependencies and hierarchy

This leaf depends on `:weft-core`, and on `:weft-navigation` as an `api` dependency because
`NavKey` appears in the deep-link API and the handler waits on `WeftNavController.attached`;
`kotlinx-coroutines-core` is `api` because the launcher exposes `StateFlow` and the guard is
`suspend`, and Compose runtime supplies the launcher and the handler lifetime. Android adds
`androidx.activity:activity-compose` for the chooser's activity result
(and `androidx.core`'s `FileProvider` with it), `compose.ui` for `LocalContext`, and
`kotlinx-coroutines-android`; iOS uses `UIKit` and `Foundation` from the platform, Desktop uses
`java.desktop`, and the Web uses the page runtime. No other Weft leaf depends on this module. It sits
under [the repository guide](../AGENTS.md) and is aligned by `:weft-bom` in the coordinated release.

## Platform boundaries

- `commonMain` — the request and result models, the launcher contract, the session machine, the link
  grammar, the resolver, and the handler. No `Context`, `Uri`, `Intent`, UIKit, DOM, or AWT type
  appears here.
- `androidMain` — the chooser is an activity result, so the host must be a `ComponentActivity`; shared
  files are written to `cacheDir/weft-share/` and leave through the merged `${applicationId}.weft.share`
  provider. The chosen target arrives through the `EXTRA_CHOSEN_COMPONENT_INTENT_SENDER` callback the
  manifest-free relay receives; Android never reports whether a target sent anything, so the result is
  `HandedOff`.
- `iosMain` — the sheet is presented from the topmost view controller of the key window, the popover
  source view and rect are always set (UIKit crashes without them on iPad), and
  `completionWithItemsHandler` is the one platform that reports the real outcome.
- `jvmMain` — there is no system share sheet in a Desktop window, so text and links go to the
  clipboard and report `CopiedToClipboard`; files report `Unavailable` because the AWT clipboard
  cannot carry a readable file grant.
- `wasmJsMain` — `navigator.share` needs a secure context and a live user gesture, so the page call
  happens synchronously inside the click; the promise's outcome is polled from a page object. Files
  travel as base64 and are capped at 8 MiB.

## Rules

- A dismissal is `Cancelled`, never `Failed`; a platform that cannot observe the hand-off says
  `HandedOff` and a screen may not claim "sent" from it.
- A platform that cannot do what the request asks says `Unavailable` with a reason; it never shares
  part of the content and never truncates a file silently.
- `commonMain` stays free of `Context`, `Uri`, `Intent`, UIKit, DOM, and AWT types.
- A deep link never crashes the app: a malformed link, an unconvertible parameter, and a throwing route
  builder are `Dropped` states with a reason.
- One deep-link handler per app. Patterns that match the same links are refused at construction, and a
  result never depends on entry order.
- The resolver does not depend on `weft-push`; the push bridge is `resolvePushRoute`, which keeps the
  legacy `record/42` token working without a server change.
- The handler keeps a link that arrives before the navigation host and applies it as soon as the
  controller reports `attached`; it waits on that signal and never polls the stack depth. The floor
  is the `weft-navigation` release that ships `attached` and `awaitAttached`.
- A link is reported by what the controller did with it, not by the call: every link is applied with
  `WeftNavOrigin.DeepLink`, an interceptor's redirect is `Handled` on the screen it chose, and its
  refusal is `Dropped(Blocked)` with the interceptor's reason in the detail. A link whose request
  never reached the interceptors stays `Pending(HostNotReady)`. The floor for that is the
  `weft-navigation` release that ships `WeftNavOrigin` and `lastRefusal`.

## Verification

```bash
./gradlew :weft-share:compileKotlinJvm :weft-share:compileKotlinWasmJs :weft-share:jvmTest
./gradlew :weft-share:compileAndroidMain :weft-share:assembleAndroidMain
./gradlew :weft-share:linkDebugFrameworkIosArm64 :weft-share:compileKotlinIosSimulatorArm64
./gradlew :weft-share:check
./gradlew verify   # root verification, including the BOM and publication metadata
```

`check` runs the shared tests, the Desktop tests, the iOS compilation, and the publication metadata
checks. The shared tests cover the link parser, pattern binding, resolver determinism and duplicate
refusal, the handler's state table, the request validation, and the session's exactly-once rule. A
live share and a universal-link verification need a device and an owned domain, so no CI job claims
one.
