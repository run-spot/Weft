# `:weft-analytics` Library

## Role

`weft-analytics` gives a Weft app one contract for what it records: events, screens, the current
user, user properties, handled errors, and the marker of a previous run's fatal error. It is published
as `run.thespot.weft:weft-analytics` and installs as `WeftAnalytics`, a `WeftPlugin` whose capability
type is `AnalyticsPlugin`, so a feature module asks `weft.get<AnalyticsPlugin>()` and never names a
provider.

The module owns the meaning and the arithmetic — the value model, the provider collection limits, the
consent state machine, the pre-consent buffer, and fan-out with per-adapter isolation. It does not own
a provider: Firebase Analytics, Crashlytics, a desktop collector, and the Web `gtag` bridge arrive as
`WeftAnalyticsAdapter` and `WeftCrashAdapter` implementations. Installing no adapter is a supported
state (`NoOpAnalytics`), because a screen must compile and run in a build that collects nothing.

## Entry points

- `AnalyticsPlugin.kt` — the capability: `status`, `events`, `issues`, `track`, `screen`, `identify`,
  `setUserProperties`, `record`, `setCrashKeys`, `breadcrumb`, `setConsent`, `flush`.
- `WeftAnalytics.kt` — the `WeftPlugin` installation point; a configuration with no adapter prepares
  `NoOpAnalytics`.
- `WeftAnalyticsConfig.kt` — adapters, crash adapters, initial consent, buffer limit, strict,
  failFast, and dispatch policy.
- `WeftAnalyticsEvent.kt` — `WeftAnalyticsEvent`, `WeftAnalyticsScreen`, `WeftAnalyticsIdentity`,
  `WeftAnalyticsError`, and `WeftAnalyticsErrorKind`.
- `WeftAnalyticsValue.kt` — the four value shapes and `asText()`.
- `WeftAnalyticsRules.kt` — the provider limits, `WeftAnalyticsOutcome`, `WeftAnalyticsRule`, and
  `WeftAnalyticsIssue` (`RuleViolation`, `AdapterFailure`, `Dropped`).
- `WeftAnalyticsStatus.kt` — `WeftAnalyticsConsent`, `WeftAnalyticsStatus` (`Off`, `Buffering`,
  `Ready`, `Degraded`), and `WeftAnalyticsOffReason`.
- `WeftAnalyticsAdapter.kt` — `WeftAnalyticsAdapter` and `WeftCrashAdapter`.
- `CompositeAnalytics.kt` — the plugin that fans out, buffers, and isolates failures; also
  `NON_FATAL_EVENT_NAME`.
- `InMemoryAnalytics.kt` — `InMemoryAnalytics` (ring-buffered adapter with `awaitEvent`),
  `ConsoleAnalytics`, and `NoSinkAnalyticsAdapter`.
- `NoOpAnalytics` in `CompositeAnalytics.kt`'s siblings — the zero-adapter plugin.
- `WeftTrackScreen.kt` — `WeftTrackScreen` and `WeftNavScreenTracker`, both Compose-scoped.
- `WeftCrashSentinel.kt` — `WeftCrashSentinel`, `WeftCrashSentinelStore`, and the
  `createWeftCrashSentinelStore()` expect declaration.
- `WeftAnalyticsEventCodec.kt` — the JSON shape the Web bridge and a debug screen use.
- `koin` — `WeftAnalyticsKoinModule` and `WeftAnalyticsWeftContribution`, which install the plugin
  with the adapters the platform can build on its own.
- `androidMain` — `initializeWeftAnalytics(context)`, `AndroidFirebaseAnalyticsAdapter`,
  `AndroidFirebaseCrashlyticsAdapter`, their factories, and the `SharedPreferences` sentinel store.
- `iosMain` — `IosFirebaseAnalyticsAdapter` over the `FirebaseAnalytics` SwiftPM product and the
  `NSUserDefaults` sentinel store.
- `jvmMain` — `DesktopAnalyticsAdapter()` (a no-sink adapter) and the temp-file sentinel store.
- `wasmJsMain` — `WebGtagAnalyticsAdapter`, `WeftAnalyticsWeb.install()`, and the `localStorage`
  sentinel store.

## Dependencies and hierarchy

This leaf depends on `:weft-core` for the plugin contract, and on `:weft-navigation` as an `api`
dependency because `WeftNavScreenTracker` takes a `WeftNavController` and a `NavKey`. Compose runtime
is `api` for the two tracking composables; `kotlinx-coroutines-core` is `api` because the contract
exposes `StateFlow` and `Flow` and a `suspend flush`. Koin annotations are `api` and `koin-core` is an
implementation detail, matching the other capability leaves. `kotlinx-serialization-json` encodes the
Web bridge's payload. Android adds `firebase-analytics` and `firebase-crashlytics`; iOS imports
`FirebaseCore` and `FirebaseAnalytics` through `swiftPMDependencies` at the Firebase version
`:weft-push` pins. No other Weft leaf depends on this module, and `:weft-bom` aligns it in the
coordinated release.

## Module rules

- `commonMain` names no platform type: no `Context`, `Bundle`, `Intent`, UIKit, DOM, or AWT type.
- The module never installs the platform's uncaught-exception handler. An app that owns one calls
  `record` before it rethrows; `WeftCrashSentinel` covers the death the process could not report.
- Rules run once, before fan-out, so two providers cannot receive differently sanitized copies of one
  event. Repairs are truncation and character removal; a name that cannot be repaired is dropped.
- Nothing is delivered while consent is `Unknown`; the buffer is memory-only on purpose, because it
  can hold identifiers. `Denied` discards the buffer and closes every adapter.
- A provider failure never reaches the caller: it becomes `WeftAnalyticsIssue.AdapterFailure` and the
  remaining adapters still receive the call.
- Collect no advertising identifier, e-mail address, phone number, or name by default; the app
  decides what a user id is.

## Verification

```sh
./scripts/verify.sh
./gradlew :weft-analytics:check
./gradlew :weft-analytics:compileKotlinJvm :weft-analytics:compileKotlinWasmJs :weft-analytics:jvmTest
./gradlew :weft-analytics:compileAndroidMain :weft-analytics:assembleAndroidMain
./gradlew :weft-analytics:linkDebugFrameworkIosArm64 :weft-analytics:compileTestKotlinIosSimulatorArm64
```

The root `./gradlew verify` also checks the BOM constraints and every publication POM. Device-level
validation (real Firebase project, real consent dialog, a browser page with gtag) stays a release
gate and is not automated here.
