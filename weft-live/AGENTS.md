# `:weft-live` Library

## Role

`weft-live` exposes a provider-neutral, finite live-activity lifecycle for user-visible progress and
status updates across Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web
(`wasmJs`). It is published as `run.thespot.weft:weft-live` and is included in the current
coordinated release and BOM through the enabled `weftLiveReleaseEnabled` gate. The local ActivityKit
façade still needs a versioned remote SwiftPM source and a separate external consumer to validate
the Apple linkage path.

## Entry points

- `WeftLive.kt` exposes the lifecycle API and `LiveActivity.kt` holds the activity models and rules.
- `LiveActivityPlatform` is the injected platform boundary, implemented by `AndroidLiveActivityPlatform`, `AppleLiveActivityPlatform`, `DesktopLiveActivityPlatform`, and `WebLiveActivityPlatform`.
- `koin/` registers the contribution that installs `WeftLive`.

## Dependencies

- Depends on: `:weft-core` for the plugin contract and, on iOS, the checked-in local `WeftLiveKit` SwiftPM façade. Desktop (`jvmMain`) and Web (`wasmJsMain`) add no external dependencies.
- Depended on by: apps that show user-visible progress; no other library leaf depends on it.
- Hierarchy: this leaf sits under [the repository guide](../AGENTS.md).

## Rules

- Keep the module inside its release gate: do not publish it until a versioned remote SwiftPM source and a separate consumer validate the Apple linkage path.
- Keep Android, UIKit, ActivityKit, WidgetKit, and `Context` types out of `commonMain`.
- Desktop and Web platforms must report `LiveActivityAvailability.Unsupported` and throw `LiveActivityException(LiveActivityFailureReason.Unsupported, ...)` from `start`, `update`, and `end` instead of silently dropping progress updates.

## Platform boundaries

- `commonMain` contains only validated activity models, lifecycle rules, and the injected
  `LiveActivityPlatform` contract. It must not import Android, UIKit, ActivityKit, WidgetKit,
  `Context`, `Activity`, or `PendingIntent` types.
- `androidMain` uses public Android notification APIs. API 36+ promotion is best-effort through the
  public Live Updates contract; older Android versions use the standard notification fallback.
  Samsung Now Bar/Now Brief placement is OEM policy and is not a private integration guarantee.
- `iosMain` imports the checked-in local `WeftLiveKit` SwiftPM façade. The consuming app owns
  `NSSupportsLiveActivities`, WidgetBundle registration, deep-link routing, and app/widget package
  linkage.
- `jvmMain` (`DesktopLiveActivityPlatform`) and `wasmJsMain` (`WebLiveActivityPlatform`) exist so
  shared composition roots compile on Desktop and Web while failing loudly when lifecycle calls are
  attempted; apps that want a custom desktop or browser indicator inject their own
  `LiveActivityPlatform`.
- Expose `WeftLive` through a Koin `WeftContribution`, but require the consuming app to provide a
  platform-specific `LiveActivityPlatform`; Android notification configuration is app-owned.
- Remote APNs/FCM updates, persistence, actions, images, foreground services, and private Samsung
  APIs are outside this slice.

## Validation

```bash
./gradlew :weft-live:compileKotlinJvm :weft-live:compileKotlinWasmJs :weft-live:jvmTest
./gradlew :weft-live:check
./gradlew :weft-live:checkPomFileForKotlinMultiplatformPublication
./gradlew :weft-live:checkPomFileForAndroidPublication
./gradlew :weft-live:checkPomFileForIosArm64Publication
./gradlew :weft-live:checkPomFileForIosSimulatorArm64Publication
./gradlew :weft-live:checkPomFileForJvmPublication
./gradlew :weft-live:checkPomFileForWasmJsPublication
swift test --package-path weft-live/iosInterop/WeftLiveKit
```

The Kotlin SwiftPM import is an Alpha feature on the repository's pinned Kotlin toolchain. Do not
upgrade Kotlin merely to make this module compile; report incompatibilities as a release gate.
