# `:weft-map:navermap` Library

## Role

`weft-navermap` is the NAVER Maps provider for the shared `MapPlugin` capability across Android,
iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`). It publishes as
`run.thespot.weft:weft-navermap` and is version-aligned by `:weft-bom`. It renders the
provider-neutral `WeftMap` content from `:weft-core` — markers, polylines, polygons, and circles on a
camera-controlled map — through NAVER's native SDK. Android uses `com.naver.maps:map-sdk` 3.24.1 and
iOS imports the locked SwiftPM `NMapsMap` 3.24.1 package, while Desktop and Web render an
unsupported placeholder surface that reports `NaverMapException` through `onError`. The KMP
framework is dynamic so consumers receive NAVER's official dynamic XCFramework; NAVER types stay
inside this module.

## Entry points

- `NaverMap.kt` exposes `NaverMap`, its `NaverMapConfig` (`ncpKeyId`), and the map renderer the shared `WeftMap` composable installs.
- `NaverMapPlatform.kt` is the common boundary; `NaverMapAndroidCoordinator` and `NaverMapIosCoordinator` drive the native map hosts.
- `NaverMapUnsupportedSurface.kt`, `jvmMain` (`NaverMapPlatform.jvm.kt`), and `wasmJsMain` (`NaverMapPlatform.wasmJs.kt`) provide the Desktop and Web placeholder surface and `NaverMapException` reporting.
- `NaverMapAndroidOverlayReconciler` and `NaverMapIosOverlayReconciler` apply overlay diffs; `NaverMapAndroidSdkInitializer` applies the NCP key ID on Android.
- Unlike the Kakao leaf there is no Koin contribution yet; a consumer installs the plugin with `Weft { install(NaverMap) { ncpKeyId = ... } }`.

## Dependencies

- Depends on: `:weft-core` for `MapPlugin`, the map content model, and the Compose surface contract; the NAVER SDK on Android and iOS. Desktop (`jvmMain`) and Web (`wasmJsMain`) add no vendor SDK.
- Depended on by: applications that select NAVER as their map provider. Never depend on `:weft-map:kakaomap`.
- Hierarchy: this leaf sits under [the repository guide](../../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** complete. KMP Android, iOS, Desktop JVM 17, and `wasmJs` targets (`weft.kmp-library` plus `weft.kmp-desktop`), dynamic Apple framework packaging, POM metadata, and Maven coordinates are configured.
- **M1 — Public contract:** implemented. `NaverMap`, `NaverMapConfig`, and `NaverMapException` bind to `:weft-core`'s `MapPlugin`.
- **M2 — Platform adapters:** Android and iOS native adapters plus Desktop JVM and Web (`wasmJs`) placeholder surfaces are implemented; runtime and remote Maven consumer validation remain pending.
- **M3 — Release candidate:** open. Validate Android/iOS CI, Apple Silicon simulator runtime behavior, and published Maven consumer linkage before release.

## Rules

- Keep NAVER SDK types out of `commonMain`; only the Android and iOS source sets may import them.
- Desktop and Web surfaces never load a vendor map SDK or DOM bridge; they render the unsupported placeholder and report `NaverMapException` once through `onError` without rendering overlay children.
- Require a non-blank `ncpKeyId` at `prepare`; never write a key value into this module or its metadata.
- Both providers implement the same `MapPlugin` type, so a second map installation fails through the core duplicate-plugin check.
- Keep the dynamic framework configuration: NAVER ships its official map framework dynamically, and a static KMP framework would not deliver it.
- Validate a change on both platform hosts and do not release without a separate iOS consumer build of the dynamic framework.

## Verification

- `./gradlew :weft-map:navermap:compileKotlinJvm :weft-map:navermap:compileKotlinWasmJs :weft-map:navermap:jvmTest`
- `./gradlew :weft-map:navermap:check`
- `./gradlew :weft-map:navermap:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-map:navermap:checkPomFileForAndroidPublication`
- `./gradlew verifyNaverMapPublication`

See [`docs/architecture/maps.md`](../../docs/architecture/maps.md) for provider setup and the shared map contract.
