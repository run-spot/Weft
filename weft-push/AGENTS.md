# `:weft-push` Library

## Role

`weft-push` exposes a Kotlin-first API for push registration and notification events across Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`). Android and iOS register with Firebase Cloud Messaging (FCM) through Firebase Installation IDs; Desktop keeps the same contract with the operating system's own notification presenter and an optional remote stream (Server-Sent Events or WebSocket); Web registers a service worker and a Web Push `PushManager` subscription. Every platform shares one message model, one processor policy, and one notification stream. It is published as `run.thespot.weft:weft-push` and version-aligned by `:weft-bom`.

## Entry points

- `PushPlugin.kt` defines the plugin contract, `FirebasePushConfig` (which carries the `desktop` and `web` blocks), `FirebasePush`, and `PushEventHub`; `PushPlatformConfig.kt` defines `DesktopPushConfig`, `WebPushConfig`, and `PushStreamProtocol`.
- `LocalPush.kt` defines `LocalPush`, the provider-free runtime: the same `PushPlugin` presentation, cancellation, and permission reads without a registration. `WeftPushAndroid.kt` holds the Android application context it needs (`WeftPushAndroid.initialize(context)`), which the Firebase adapter falls back to only when the app configured no `FirebaseApp`.
- `PushMessageProcessor.kt` is the app-provided policy, and `PushPayloadCodec.kt` decodes the stream and browser payload envelope into `PushRemoteMessage`; both are used unchanged on every platform.
- `WeftFirebaseMessagingService` and `AndroidPushNotificationService` handle Android delivery; the iOS payload path normalizes APNs content into the same message model.
- `FirebasePush.jvm.kt` (`DesktopPushRuntime`) presents notifications through `DesktopNotificationDispatcher.kt` (macOS `osascript`, Windows PowerShell toast, Linux `notify-send`, or an explicit unsupported presenter) and reads `DesktopPushStream.kt` when `DesktopPushConfig.streamUrl` is set.
- `FirebasePush.wasmJs.kt` (`WebPushRuntime`) plus `WebPushJs.kt` wraps the browser `Notification`, service worker, and `PushManager` APIs; `src/wasmJsMain/resources/weft-push-sw.js` is the service worker the consuming app serves.
- `SseEventAccumulator.kt` splits `text/event-stream` bodies, and `koin/` registers the contribution.

## Dependencies

- Depends on: `:weft-core`, `kotlinx-coroutines-core`, Koin annotations, and `kotlinx-serialization-json` in `commonMain`; the Firebase messaging SDK in the Android and iOS source sets. Desktop uses the JDK `java.net.http` client and `ProcessBuilder`; Web uses browser APIs only. No push SDK is added to Desktop or Web.
- Depended on by: apps that receive push; no other library leaf depends on it.
- Hierarchy: this leaf sits under [the repository guide](../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** complete. KMP Android, iOS, Desktop JVM 17, and `wasmJs` targets (`weft.kmp-library` plus `weft.kmp-desktop`), shared conventions, Apache-2.0 POM metadata, and Central staging are configured.
- **M1 — Public contract:** implemented. Common models expose provider registration IDs, normalized remote messages, notification requests, processing decisions, a configurable processor, permission status, registration lifecycle, and Flow cancellation semantics without platform types.
- **M2 — Platform adapters:** implemented for Firebase FID registration, Android message processing and notification display, iOS payload normalization and local notification display, Desktop OS notification presentation with the optional SSE/WebSocket bridge, and Web Push subscription plus service-worker presentation. The app-owned iOS Notification Service Extension sample runs the same Kotlin processor before APNs displays a mutable alert.
- **M3 — Release candidate:** open. Validate permission denial, FID rotation, data-only Android and mutable-content iOS delivery, Notification Service Extension linkage in a consumer Xcode project, Firebase SDK redistribution terms, a real Desktop notification session per OS, a served `weft-push-sw.js` with a VAPID key, and physical-device behavior before release.

## Rules

- Keep `Context`, APNs types, notification framework objects, and provider SDK types out of `commonMain`.
- Model permission and delivery differences explicitly; do not imply equivalent platform behavior without evidence. Desktop reports only `GRANTED`/`UNAVAILABLE` because it cannot query an OS authorization state; Web maps `Notification.permission` and reports `UNAVAILABLE` when the browser exposes no `Notification`, `ServiceWorker`, or `PushManager` API.
- Desktop and Web must never claim FCM delivery. They keep the contract installed, present through their own OS or browser APIs, and report `PushPermissionStatus.UNAVAILABLE` when no presenter or browser API exists instead of pretending to receive push.
- Desktop starts a remote connection only when `DesktopPushConfig.streamUrl` is set, reconnects with backoff, sends nothing upstream, and reuses `PushEventHub` so one `PushMessageProcessor` governs every platform.
- Web never installs a service worker on the app's behalf: the app serves `src/wasmJsMain/resources/weft-push-sw.js` at `WebPushConfig.serviceWorkerUrl` and owns its VAPID key. A browser prompt must be requested from a user gesture (`FirebasePush.requestNotificationPermission()`).
- `cancelNotification` must state its platform limit rather than fail: Desktop cannot dismiss macOS or Windows notifications, Linux closes through `gdbus` when available, and Web closes its service-worker notifications by tag.
- Add dependencies only to the source set that needs them.
- Expose `FirebasePush` through a Koin `WeftContribution`; accept an optional app-provided `PushMessageProcessor` and retain the library default when no definition is present.
- Keep `LocalPush` free of any provider SDK call: it must present, cancel, and read the permission through the same platform code `FirebasePush` uses, report `registrationId` as `null`, and answer `register()` with a `PushException` that names the provider adapter to install instead. A build installs one or the other - both provide `PushPlugin`.
- Do not release the empty M0 scaffold.
- Use Firebase Installation IDs for registration; do not introduce deprecated FCM token APIs.
- Do not own or replace the app's `UNUserNotificationCenterDelegate`. iOS apps forward callbacks into the shared stream and decide foreground presentation.
- Do not put product-specific event names or routing policy in `weft-push`; expose a common processor for apps to implement.
- A consuming app owns its Notification Service Extension target. It may use the shared processor for `mutable-content` alerts and rich-media notification handling.

## Verification

- `./gradlew :weft-push:compileKotlinJvm :weft-push:compileKotlinWasmJs :weft-push:jvmTest`
- `./gradlew :weft-push:check`
- `./gradlew :weft-push:checkPomFileForKotlinMultiplatformPublication :weft-push:checkPomFileForJvmPublication :weft-push:checkPomFileForWasmJsPublication`

Firebase's iOS SwiftPM import is Alpha in the pinned Kotlin toolchain. Keep its lock file and consumer-linkage evidence with the module before declaring a release candidate. The Wasm target has no browser test environment by design, so Web behavior is verified by compiling the target and by the shared-JVM tests of the payload codec and stream parser.
