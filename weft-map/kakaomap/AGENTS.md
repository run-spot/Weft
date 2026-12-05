# `:weft-map:kakaomap` Library

## Role

`weft-kakaomap` is the Kakao Maps provider for the shared `MapPlugin` capability across Android,
iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`). It publishes as
`run.thespot.weft:weft-kakaomap` and is version-aligned by `:weft-bom`. It translates the
provider-neutral `WeftMap` content from `:weft-core` into Kakao Maps overlays: markers, polylines,
polygons, and circles on a camera-controlled map. Android uses the Kakao Maps Android SDK 2.15.2 and
iOS imports the locked SwiftPM `KakaoMapsSDK-SPM` 2.12.19 package. Web (`wasmJs`) mounts the
official Kakao Maps Web JS SDK (`dapi.kakao.com/v2/maps/sdk.js`) in a fixed DOM container synced to
the Compose layout, and Desktop (`jvm`) hosts the same Web JS SDK page inside the OS web view from
`:weft-webview`. Kakao vendor types stay inside this module; the public contract is `:weft-core`'s
map model.

## Entry points

- `KakaoMap.kt` exposes `KakaoMap`, its `KakaoMapConfig` (`nativeAppKey`, `javascriptKey`,
  `webBaseUrl`), and the map renderer the shared `WeftMap` composable installs.
- `KakaoMapPlatform.kt` is the common boundary; `KakaoMapAndroidCoordinator` and
  `KakaoMapIosCoordinator` drive the native mobile map hosts.
- `KakaoMapWeb.kt` and `KakaoMapWebSession.kt` own the Web/Desktop HTML page, embedded JavaScript
  runtime (`window.__weftKakaoMap`), JSON payload encoding, and event decoding/session dispatch.
- `wasmJsMain` (`KakaoMapPlatform.wasmJs.kt`, `KakaoMapWebDom.wasmJs.kt`) positions a browser DOM
  container over the Compose canvas and drives `window.__weftKakaoMap` directly.
- `jvmMain` (`KakaoMapPlatform.jvm.kt`, `KakaoMapWebView.jvm.kt`) hosts `KakaoMapWeb.page` inside
  `WeftWebView` under `webBaseUrl`, sends state updates with `evaluateJavaScript`, and polls
  `window.__weftKakaoMap.popEvents()`.
- `KakaoMapUnsupportedSurface.kt` provides `KakaoMapNoticeSurface`, `KakaoMapNoticeCard`, and
  `kakaoMapMissingJavascriptKey()` when Web or Desktop starts without a JavaScript key or reports a
  runtime error.
- `KakaoMapAndroidShapeReconciler` and `KakaoMapIosShapeReconciler` apply overlay diffs, and the
  overlay style registry carries per-overlay appearance.
- `koin/KakaoMapWeftContribution.kt` reads `weft.kakaoMap.nativeAppKey` from the consumer's Koin
  properties and installs the plugin.

## Dependencies

- Depends on: `:weft-core` for `MapPlugin`, the map content model, and the Compose surface contract;
  `kotlinx-serialization-json` in `commonMain` for the Web/Desktop JS bridge protocol; the Kakao
  SDK on Android and iOS; and `:weft-webview` on Desktop (`jvmMain`) to host the Web JS SDK page.
  Web (`wasmJsMain`) adds no Gradle vendor SDK and loads the JS SDK at runtime in the browser.
- Depended on by: applications that select Kakao as their map provider. Never depend on
  `:weft-map:navermap`.
- Hierarchy: this leaf sits under [the repository guide](../../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** complete. KMP Android, iOS, Desktop JVM 17, and `wasmJs`
  targets (`weft.kmp-library` plus `weft.kmp-desktop`), shared conventions, POM metadata, and Maven
  coordinates are configured.
- **M1 — Public contract:** implemented. `KakaoMap`, `KakaoMapConfig`, `KakaoMapException`, and the
  Koin `WeftContribution` bind to `:weft-core`'s `MapPlugin`.
- **M2 — Platform adapters:** Android and iOS native adapters plus Web (`wasmJs`) DOM and Desktop
  (`jvm`) `:weft-webview` JS-SDK surfaces are implemented. Web/Desktop rendering is verified by
  compilation and unit tests, not by a live browser in CI; runtime and remote-consumer validation
  remain open.
- **M3 — Release candidate:** open. Validate Android/iOS CI compilation, live browser/desktop
  runtime behavior, and published Maven consumer linkage before release.

## Rules

- Keep Kakao SDK types out of `commonMain`; only the Android and iOS source sets may import native
  SDK types, and all JS SDK interaction stays inside `KakaoMapWeb.runtimeScript`.
- Kakao issues one key per platform: Android and iOS use `KakaoMapConfig.nativeAppKey`, while Web
  and Desktop require `KakaoMapConfig.javascriptKey`. Leaving `javascriptKey` blank keeps mobile
  adapters working and makes Web/Desktop render `KakaoMapNoticeSurface` and report
  `KakaoMapException` without loading the JS SDK.
- Desktop loads the map document under `KakaoMapConfig.webBaseUrl` (default `https://localhost/`);
  the app must register that origin as a Web domain in the Kakao Developers console. Web ignores
  `webBaseUrl` because the browser's own origin applies.
- The Koin contribution reads only `weft.kakaoMap.nativeAppKey`; Koin generates
  `getProperty` for it without a default. A Koin-scanned app that renders the map on Web or Desktop
  therefore passes `javascriptKey` through its own `WeftContribution`, because a second `KakaoMap`
  install is rejected as a duplicate provider.
- Never write a key value into this module or its annotation metadata.
- Both providers implement the same `MapPlugin` type, so a second map installation fails through the
  core duplicate-plugin check. Do not add a fallback that silently replaces the first provider.
- Validate a change against all affected platform hosts: Android, iOS, Desktop JVM, and Web Wasm.
- Do not release without validating the Android and iOS publication metadata and a separate
  Android/iOS consumer.

## Verification

- `./gradlew :weft-map:kakaomap:compileKotlinJvm :weft-map:kakaomap:compileKotlinWasmJs :weft-map:kakaomap:jvmTest`
- `./gradlew :weft-map:kakaomap:check`
- `./gradlew :weft-map:kakaomap:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-map:kakaomap:checkPomFileForAndroidPublication`
- `./gradlew verifyKakaoMapPublication`

Web and Desktop rendering is verified by compilation and unit tests (payload encoding, key escaping,
event decoding, and session dispatch), not by a live browser in CI.

See [`docs/architecture/maps.md`](../../docs/architecture/maps.md) for provider setup and the shared
map contract.
