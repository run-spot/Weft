# `:weft-map:kakaomap` Library

## Role

`weft-kakaomap` is the Kakao Maps provider for the shared `MapPlugin` capability across Android,
iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`). It publishes as
`run.thespot.weft:weft-kakaomap` and is version-aligned by `:weft-bom`. It translates the
provider-neutral `WeftMap` content from `:weft-core` into Kakao Maps overlays: markers, polylines,
polygons, and circles on a camera-controlled map. Android uses the Kakao Maps Android SDK 2.15.2 and
iOS imports the locked SwiftPM `KakaoMapsSDK-SPM` 2.12.19 package, while Desktop and Web render an
unsupported placeholder surface that reports `KakaoMapException` through `onError`. Kakao vendor
types stay inside this module; the public contract is `:weft-core`'s map model.

## Entry points

- `KakaoMap.kt` exposes `KakaoMap`, its `KakaoMapConfig` (`nativeAppKey`), and the map renderer the shared `WeftMap` composable installs.
- `KakaoMapPlatform.kt` is the common boundary; `KakaoMapAndroidCoordinator` and `KakaoMapIosCoordinator` drive the native map hosts.
- `KakaoMapUnsupportedSurface.kt`, `jvmMain` (`KakaoMapPlatform.jvm.kt`), and `wasmJsMain` (`KakaoMapPlatform.wasmJs.kt`) provide the Desktop and Web placeholder surface and `KakaoMapException` reporting.
- `KakaoMapAndroidShapeReconciler` and `KakaoMapIosShapeReconciler` apply overlay diffs, and the overlay style registry carries per-overlay appearance.
- `koin/KakaoMapWeftContribution.kt` reads `weft.kakaoMap.nativeAppKey` from the consumer's Koin properties and installs the plugin.

## Dependencies

- Depends on: `:weft-core` for `MapPlugin`, the map content model, and the Compose surface contract; the Kakao SDK on Android and iOS. Desktop (`jvmMain`) and Web (`wasmJsMain`) add no vendor SDK.
- Depended on by: applications that select Kakao as their map provider. Never depend on `:weft-map:navermap`.
- Hierarchy: this leaf sits under [the repository guide](../../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** complete. KMP Android, iOS, Desktop JVM 17, and `wasmJs` targets (`weft.kmp-library` plus `weft.kmp-desktop`), shared conventions, POM metadata, and Maven coordinates are configured.
- **M1 — Public contract:** implemented. `KakaoMap`, `KakaoMapConfig`, `KakaoMapException`, and the Koin `WeftContribution` bind to `:weft-core`'s `MapPlugin`.
- **M2 — Platform adapters:** Android and iOS native adapters plus Desktop JVM and Web (`wasmJs`) placeholder surfaces are implemented; CI, runtime, and remote-consumer validation remain pending.
- **M3 — Release candidate:** open. Validate Android/iOS CI compilation, runtime behavior, and published Maven consumer linkage before release.

## Rules

- Keep Kakao SDK types out of `commonMain`; only the Android and iOS source sets may import them.
- Desktop and Web surfaces never load a vendor map SDK or DOM bridge; they render the unsupported placeholder and report `KakaoMapException` once through `onError` without invoking `callbacks.onReady` or rendering overlay children.
- Read the native app key from the consumer's Koin property `weft.kakaoMap.nativeAppKey`; never write a key value into this module or its annotation metadata.
- Both providers implement the same `MapPlugin` type, so a second map installation fails through the core duplicate-plugin check. Do not add a fallback that silently replaces the first provider.
- Validate a change against both platform hosts: overlay reconciliation is per-platform code, and Android and iOS SDK behavior differs.
- Do not release without validating the Android and iOS publication metadata and a separate Android/iOS consumer.

## Verification

- `./gradlew :weft-map:kakaomap:compileKotlinJvm :weft-map:kakaomap:compileKotlinWasmJs :weft-map:kakaomap:jvmTest`
- `./gradlew :weft-map:kakaomap:check`
- `./gradlew :weft-map:kakaomap:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-map:kakaomap:checkPomFileForAndroidPublication`
- `./gradlew verifyKakaoMapPublication`

See [`docs/architecture/maps.md`](../../docs/architecture/maps.md) for provider setup and the shared map contract.
