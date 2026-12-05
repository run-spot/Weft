# `:weft-map:navermap` Library

## Role

`weft-navermap` is the NAVER Maps provider for the shared `MapPlugin` capability across Android,
iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`). It publishes as
`run.thespot.weft:weft-navermap` and is version-aligned by `:weft-bom`. It renders the
provider-neutral `WeftMap` content from `:weft-core` — markers, polylines, polygons, and circles on
a camera-controlled map. Android uses `com.naver.maps:map-sdk` 3.24.1 and iOS imports the locked
SwiftPM `NMapsMap` 3.24.1 package. Web (`wasmJs`) mounts the official NAVER Maps Web JS v3 SDK
(`oapi.map.naver.com/openapi/v3/maps.js`) in a fixed DOM container synced to the Compose layout,
and Desktop (`jvm`) hosts the same Web JS v3 page inside the OS web view from `:weft-webview`. The
KMP framework is dynamic so consumers receive NAVER's official dynamic XCFramework; NAVER types
stay inside this module.

## Entry points

- `NaverMap.kt` exposes `NaverMap`, its `NaverMapConfig` (`ncpKeyId`, `webBaseUrl`), and the map
  renderer the shared `WeftMap` composable installs.
- `NaverMapPlatform.kt` is the common boundary; `NaverMapAndroidCoordinator` and
  `NaverMapIosCoordinator` drive the native mobile map hosts.
- `NaverMapWeb.kt` and `NaverMapWebSession.kt` own the Web/Desktop HTML page, embedded JavaScript
  runtime (`window.__weftNaverMap`), JSON payload encoding, and event decoding/session dispatch.
- `wasmJsMain` (`NaverMapPlatform.wasmJs.kt`, `NaverMapWebDom.wasmJs.kt`) positions a browser DOM
  container over the Compose canvas and drives `window.__weftNaverMap` directly.
- `jvmMain` (`NaverMapPlatform.jvm.kt`, `NaverMapWebView.jvm.kt`) hosts `NaverMapWeb.page` inside
  `WeftWebView` under `webBaseUrl`, sends state updates with `evaluateJavaScript`, and polls
  `window.__weftNaverMap.popEvents()`.
- `NaverMapUnsupportedSurface.kt` provides `NaverMapNoticeSurface`, `NaverMapNoticeCard`, and
  `naverMapMissingNcpKeyId()` when Web or Desktop starts without an NCP key ID or reports a runtime
  error.
- `NaverMapAndroidOverlayReconciler` and `NaverMapIosOverlayReconciler` apply overlay diffs;
  `NaverMapAndroidSdkInitializer` applies the NCP key ID on Android.
- Unlike the Kakao leaf there is no Koin contribution yet; a consumer installs the plugin with
  `Weft { install(NaverMap) { ncpKeyId = ... } }`.

## Dependencies

- Depends on: `:weft-core` for `MapPlugin`, the map content model, and the Compose surface contract;
  `kotlinx-serialization-json` in `commonMain` for the Web/Desktop JS bridge protocol; the NAVER
  SDK on Android and iOS; and `:weft-webview` on Desktop (`jvmMain`) to host the Web JS v3 page.
  Web (`wasmJsMain`) adds no Gradle vendor SDK and loads the JS SDK at runtime in the browser.
- Depended on by: applications that select NAVER as their map provider. Never depend on
  `:weft-map:kakaomap`.
- Hierarchy: this leaf sits under [the repository guide](../../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** complete. KMP Android, iOS, Desktop JVM 17, and `wasmJs`
  targets (`weft.kmp-library` plus `weft.kmp-desktop`), dynamic Apple framework packaging, POM
  metadata, and Maven coordinates are configured.
- **M1 — Public contract:** implemented. `NaverMap`, `NaverMapConfig`, and `NaverMapException` bind
  to `:weft-core`'s `MapPlugin`.
- **M2 — Platform adapters:** Android and iOS native adapters plus Web (`wasmJs`) DOM and Desktop
  (`jvm`) `:weft-webview` JS-SDK surfaces are implemented. Web/Desktop rendering is verified by
  compilation and unit tests, not by a live browser in CI; runtime and remote Maven consumer
  validation remain open.
- **M3 — Release candidate:** open. Validate Android/iOS CI, Apple Silicon simulator and live
  browser/desktop runtime behavior, and published Maven consumer linkage before release.

## Rules

- Keep NAVER SDK types out of `commonMain`; only the Android and iOS source sets may import native
  SDK types, and all JS SDK interaction stays inside `NaverMapWeb.runtimeScript`.
- Require a non-blank `ncpKeyId` at `prepare`; never write a key value into this module or its
  metadata. The same `ncpKeyId` authorizes the mobile SDKs and Web Dynamic Map (Web and Desktop).
- Desktop loads the map document under `NaverMapConfig.webBaseUrl` (default `https://localhost/`);
  the app must register that origin as a Web Service URL for the NCP application. Web ignores
  `webBaseUrl` because the browser's own origin applies.
- Both providers implement the same `MapPlugin` type, so a second map installation fails through the
  core duplicate-plugin check.
- Keep the dynamic framework configuration: NAVER ships its official map framework dynamically, and
  a static KMP framework would not deliver it.
- Validate a change on all affected platform hosts and do not release without a separate iOS
  consumer build of the dynamic framework.

## Verification

- `./gradlew :weft-map:navermap:compileKotlinJvm :weft-map:navermap:compileKotlinWasmJs :weft-map:navermap:jvmTest`
- `./gradlew :weft-map:navermap:check`
- `./gradlew :weft-map:navermap:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-map:navermap:checkPomFileForAndroidPublication`
- `./gradlew verifyNaverMapPublication`

Web and Desktop rendering is verified by compilation and unit tests (payload encoding, key escaping,
event decoding, and session dispatch), not by a live browser in CI.

See [`docs/architecture/maps.md`](../../docs/architecture/maps.md) for provider setup and the shared
map contract.
