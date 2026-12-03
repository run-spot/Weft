# `:weft-push` Library

## Role

`weft-push` exposes a Kotlin-first API for push registration and notification events across Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`). Its first provider is Firebase Cloud Messaging (FCM) on Android and iOS, using Firebase's FID-based registration, while Desktop and Web keep the contract installed and report `PushPermissionStatus.UNAVAILABLE`. It is published as `run.thespot.weft:weft-push` and version-aligned by `:weft-bom`.

## Entry points

- `PushPlugin.kt` defines the plugin contract and `FirebasePush` is the provider implementation.
- `WeftFirebaseMessagingService` and `AndroidPushNotificationService` handle Android delivery; the iOS payload path normalizes APNs content into the same message model.
- `FirebasePush.jvm.kt` (`DesktopPushRuntime`) and `FirebasePush.wasmJs.kt` (`WebPushRuntime`) provide no-op registration and `PushPermissionStatus.UNAVAILABLE` runtimes so shared composition roots compile on Desktop and Web.
- `PushMessageProcessor.kt` is the app-provided hook, and `koin/` registers the contribution.

## Dependencies

- Depends on: `:weft-core` and, in the Android and iOS source sets, the Firebase messaging SDK. Desktop (`jvmMain`) and Web (`wasmJsMain`) add no external push SDK.
- Depended on by: apps that receive push; no other library leaf depends on it.
- Hierarchy: this leaf sits under [the repository guide](../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** complete. KMP Android, iOS, Desktop JVM 17, and `wasmJs` targets (`weft.kmp-library` plus `weft.kmp-desktop`), shared conventions, Apache-2.0 POM metadata, and Central staging are configured.
- **M1 — Public contract:** implemented. Common models expose provider registration IDs, normalized remote messages, notification requests, processing decisions, a configurable processor, permission status, registration lifecycle, and Flow cancellation semantics without platform types.
- **M2 — Platform adapters:** implemented for Firebase FID registration, Android message processing and notification display, iOS payload normalization and local notification display, and Desktop/Web `UNAVAILABLE` runtimes. The app-owned iOS Notification Service Extension sample runs the same Kotlin processor before APNs displays a mutable alert.
- **M3 — Release candidate:** open. Validate permission denial, FID rotation, data-only Android and mutable-content iOS delivery, Notification Service Extension linkage in a consumer Xcode project, Firebase SDK redistribution terms, and physical-device behavior before release.

## Rules

- Keep `Context`, APNs types, notification framework objects, and provider SDK types out of `commonMain`.
- Model permission and delivery differences explicitly; do not imply equivalent platform behavior without evidence.
- Desktop and Web builds must report `PushPermissionStatus.UNAVAILABLE` and treat registration and local notification presentation as no-ops rather than pretending to receive FCM push; apps needing desktop or browser notifications integrate those platform APIs outside this module.
- Add dependencies only to the source set that needs them.
- Expose `FirebasePush` through a Koin `WeftContribution`; accept an optional app-provided `PushMessageProcessor` and retain the library default when no definition is present.
- Do not release the empty M0 scaffold.
- Use Firebase Installation IDs for registration; do not introduce deprecated FCM token APIs.
- Do not own or replace the app's `UNUserNotificationCenterDelegate`. iOS apps forward callbacks into the shared stream and decide foreground presentation.
- Do not put product-specific event names or routing policy in `weft-push`; expose a common processor for apps to implement.
- A consuming app owns its Notification Service Extension target. It may use the shared processor for `mutable-content` alerts and rich-media notification handling.

## Verification

- `./gradlew :weft-push:compileKotlinJvm :weft-push:compileKotlinWasmJs :weft-push:jvmTest`
- `./gradlew :weft-push:check`
- `./gradlew :weft-push:checkPomFileForKotlinMultiplatformPublication :weft-push:checkPomFileForJvmPublication :weft-push:checkPomFileForWasmJsPublication`

Firebase's iOS SwiftPM import is Alpha in the pinned Kotlin toolchain. Keep its lock file and consumer-linkage evidence with the module before declaring a release candidate.
