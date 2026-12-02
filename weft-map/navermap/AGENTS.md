# `:weft-map:navermap` Library

## Role

`weft-navermap` is the NAVER Maps provider for the shared `MapPlugin` capability. It publishes as
`run.thespot.weft:weft-navermap` and is version-aligned by `:weft-bom`. It renders the
provider-neutral `WeftMap` content from `:weft-core` — markers, polylines, polygons, and circles on a
camera-controlled map — through NAVER's native SDK. Android uses `com.naver.maps:map-sdk` 3.24.1 and
iOS imports the locked SwiftPM `NMapsMap` 3.24.1 package. The KMP framework is dynamic so consumers
receive NAVER's official dynamic XCFramework; NAVER types stay inside this module.

## Entry points

- `NaverMap.kt` exposes `NaverMap`, its `NaverMapConfig` (`ncpKeyId`), and the map renderer the shared `WeftMap` composable installs.
- `NaverMapPlatform.kt` is the common boundary; `NaverMapAndroidCoordinator` and `NaverMapIosCoordinator` drive the native map hosts.
- `NaverMapAndroidOverlayReconciler` and `NaverMapIosOverlayReconciler` apply overlay diffs; `NaverMapAndroidSdkInitializer` applies the NCP key ID on Android.
- Unlike the Kakao leaf there is no Koin contribution yet; a consumer installs the plugin with `Weft { install(NaverMap) { ncpKeyId = ... } }`.

## Dependencies

- Depends on: `:weft-core` for `MapPlugin`, the map content model, and the Compose surface contract; the NAVER SDK on each platform.
- Depended on by: applications that select NAVER as their map provider. Never depend on `:weft-map:kakaomap`.

## Rules

- Keep NAVER SDK types out of `commonMain`; only the platform source sets may import them.
- Require a non-blank `ncpKeyId` at `prepare`; never write a key value into this module or its metadata.
- Both providers implement the same `MapPlugin` type, so a second map installation fails through the core duplicate-plugin check.
- Keep the dynamic framework configuration: NAVER ships its official map framework dynamically, and a static KMP framework would not deliver it.
- Validate a change on both platform hosts and do not release without a separate iOS consumer build of the dynamic framework.

## Verification

- `./gradlew :weft-map:navermap:check`
- `./gradlew :weft-map:navermap:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-map:navermap:checkPomFileForAndroidPublication`
- `./gradlew verifyNaverMapPublication`

See [`docs/architecture/maps.md`](../../docs/architecture/maps.md) for provider setup and the shared map contract.
