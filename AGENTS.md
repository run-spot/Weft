# Weft contributor and agent guide

## Purpose

Weft documents and scaffolds KMP/CMP projects and hosts independent KMP bridge libraries. Architecture docs are the source of truth; skills route work through those docs, and the CLI turns a selected profile into a reviewable directory skeleton.

## Workflow

1. Fetch remote refs before reviewing or changing repository work: `git fetch --all --prune`.
2. Read the relevant page in `docs/README.md` and the nearest `AGENTS.md`.
3. Separate verified facts, Weft recommendations, and open decisions. Add an official source and review date to toolchain claims.
4. Update profiles, scaffold behavior, docs, skills, Gradle conventions, and module milestones together when their contract changes.
5. Run `./scripts/verify.sh` after changing the harness or skills, and `./gradlew verify` after changing Gradle builds, modules, or publication metadata.

## Repository language

Write tracked repository content in English, including documentation, skills, CLI output, and release notes. Keep Korean conversation notes outside the repository.

## Architecture invariants

- Choose the UI-sharing boundary from product needs; every Weft app profile selects Spring Boot, Supabase, or client-only (`backend: none`). Client-only means no Weft-operated backend is generated and no server or Supabase module is included. Ask whether the team will operate a separate server: choose Spring Boot if yes; if no, choose Supabase when the app still needs a backend, or client-only only when it needs none.
- Use OAuth 2.0 Authorization Code with PKCE for native app sign-in. This is a Weft architecture policy; PKCE itself does not require an application backend.
- Application modules use the strict direct-dependency allowlist in `harness/dependency-policy.json`; do not add one-off third-party libraries.
- Every Weft app requires Ktor Client/Ktorfit/Kotlin Serialization for HTTP, Koin Annotations for the app graph, exactly one Weft design system for Compose UI, Navigation 3 (`nav3`) through `weft-navigation`, a multi-project Gradle build, and an included `build-logic` build with `weft.*` convention plugins. Do not offer these as optional alternatives. The design system is `:weft-designsystem:montage` (Montage KMP, the default when the choice is unspecified), `:weft-designsystem:material3`, or `:weft-designsystem:miuix`; an app installs exactly one. App and feature modules never depend on or import an underlying library (montage-kmp, Compose Material/Material3, MIUIX) directly: screens use the `Weft*` components and `WeftTheme` tokens from `:weft-core`, and `verifyWeftDependencies` fails a direct dependency.
- App navigation uses Weft's Navigation 3 policy: feature modules declare `@Serializable` `NavKey` routes and a `@Factory(binds = [WeftNavEntry::class])` `WeftNavEntry`, and the presentation module collects every contribution with `koin.getAll<WeftNavEntry>()` before rendering `WeftNavHost`. The host derives the polymorphic `NavKey` serializers module from the same contributions, so adding a feature never edits the host. `WeftNavTransitions` is the default push/pop/predictive transition set, including the RunTheSpot 5% slide plus fade and the platform predictive-pop behavior. Do not add Compose Navigation, Voyager, Decompose, or an app-owned back stack. See `docs/architecture/navigation.md`.
- App client modules live in top-level `core/<capability>` and `feature/<capability>` namespaces, mapped to `:core:<capability>` and `:feature:<capability>` Gradle projects. Do not add a `shared/` wrapper directory.
- App modules declare standard libraries directly in their owning modules; app convention plugins own shared build configuration and turn on dependency verification by default.
- Kotlin owns app startup, `UIApplicationDelegate`-level behavior, app UI, and business logic. Swift app code is limited to a thin Xcode bootstrap, widgets/extensions, or the approved Objective-C-visible SDK façade.
- Keep Android and iOS entry points distinct from shared implementation where the selected profile requires it.
- Keep Android framework types out of commonMain contracts. Android API familiarity may guide semantics, but must not leak Context, Activity, or AndroidX types into common APIs.
- Keep every Weft capability registration in `:weft-core`'s `WeftConfig` contract. App composition roots use Koin Annotations to aggregate `WeftContribution` values; keep `:weft-core` independent of Koin. The direct `Weft { install(...) }` API remains available to library consumers. Plugins of one capability family declare the same plugin type (`KClass`), and a second installation for the same type must fail fast rather than replace the first. App code must not rebuild the graph with the Koin DSL, and `verifyWeftPlugins` fails `startKoin { modules(module { ... }) }`, `module { single { ... } }`, and a `Weft { install(...) }` factory unless the file records `WEFT_ALLOW_MANUAL_KOIN_DSL` or `WEFT_ALLOW_MANUAL_WEFT_INSTALL` with a reason.
- Hand the runtime to Compose through `WeftApp(weft) { ... }` and read it with `LocalWeft.current`; do not pass a `Weft` parameter through every composable. A composable that reads `LocalWeft` outside `WeftApp` fails during composition, which is the intended signal.
- Verify plugin wiring with `:weft-gradle-plugin`: `verifyWeftPlugins` runs inside `check` and must stay offline, and it also blocks secrets that must not ship in client code (a Supabase `service_role` JWT, provider tokens such as `sk-`/`ghp_`/`AKIA...`, private key blocks, and privileged properties like `serviceRoleKey` in install or Koin property configuration) while never printing the value; `verifyWeftHealth` performs credentialed network probes and must not be wired into `check`; generic consumers opt into `verifyWeftDependencies`, while Weft app convention plugins enable it by default.
- Preview every UI composable: each concrete `@Composable` in scanned sources carries `@Preview @Composable` coverage with deterministic sample state, and `verifyWeftPlugins` fails when it does not. The scanner checks annotation/call structure only; fake-data and network-free preview behavior are authoring/review requirements. A non-previewable platform adapter or SDK bridge uses a function-level `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` with `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` on the directly preceding line; file-level suppression never applies. The rule stays offline and structural: it resolves only canonical Compose annotation identities, direct imports and aliases of them, and source `typealias` chains.
- Treat SwiftPM import, Kotlin framework export, and Swift implementation of Kotlin contracts as separate interop directions.
- Treat `backend: spring-boot`, `backend: supabase`, and `backend: none` as the only supported app profile values. Ask whether the team will operate a separate server: choose Spring Boot for that path; choose Supabase when a backend is needed without a separately operated server; choose client-only when the app needs no backend at all. OAuth 2.0 Authorization Code with PKCE remains Weft's native sign-in policy, and PKCE itself does not require an application backend.
- Every module keeps a hierarchical `AGENTS.md` landmark: the root `AGENTS.md` maps the modules, and each module directory keeps a short `AGENTS.md` that names the module and states its role, entry points and public API, dependencies and hierarchy, module rules, and verification commands. A working relative link to the parent `AGENTS.md` satisfies the hierarchy section. `verifyWeftAgents` runs inside `check` and fails a module whose document is missing, misnamed, a placeholder, or incomplete; `./scripts/verify.sh` applies the same rule to this repository's Gradle modules. Add a new module together with its landmark.
- A scaffold is not build-ready unless its Gradle/Xcode files and CI prove that claim. The current CLI selects target platforms (`--targets` for `android`, `ios`, `desktop`, `wasm`; default `android, ios`) and generates a structural Gradle build skeleton, conventions, and platform entry points, but does not pin a validated toolchain tuple, generate an Xcode project, or prove a build.

## Toolchain policy

The official Kotlin/Gradle/AGP compatibility table is authoritative for supported tuples. Keep experimental tuples separate from supported tuples and label the source and last-reviewed date. Recheck official Kotlin, Android, Compose Multiplatform, and Apple documentation before changing version recommendations.

## Validation

~~~bash
./scripts/verify.sh
./gradlew verify
./gradlew :weft-gradle-plugin:test
~~~

The script checks profile manifests, required docs, skill frontmatter, Markdown links, module `AGENTS.md` landmarks, the required app stack, Gradle structure, and generated project layouts. The Gradle task checks library modules, BOM constraints, and Gradle plugin publication metadata. Neither task publishes artifacts. `verifyWeftHealth` is the only task that reaches a provider, and it runs on request only. Build and publish Apple XCFrameworks only from a macOS release job.

## Gradle libraries and release safety

- `build-logic` owns shared KMP and Maven Central conventions; read its nearest `AGENTS.md` before changing conventions.
- `weft-core`, `weft-map:kakaomap`, `weft-map:navermap`, `weft-sensor:gps`, `weft-game:unity`, `weft-game:bevy`, `weft-webview`, `weft-ads`, `weft-login`, `weft-push`, `weft-bluetooth`, and `weft-billing` are KMP publication units with independent API milestones; `weft-map`, `weft-sensor`, and `weft-game` are namespace projects, and `weft-bom` aligns the default published artifacts.
- Keep credentials and signing keys out of tracked files. Configure them as Gradle properties or GitHub Actions secrets.
- Do not run a Maven Central publication task unless the maintainer explicitly requests a release. Published Central coordinates are immutable.

## Gradle library map

- `build-logic`: shared KMP target, toolchain, POM, signing, Compose compiler, and JVM plugin conventions, plus the opt-in JVM and Wasm convention for Desktop and Web-enabled libraries.
- `:weft-core`: plugin installation contract (`Weft`, `WeftConfig`, `WeftPlugin`, `WeftContribution`, `Weft.get`), the Compose entry point (`LocalWeft`, `WeftApp`), and the health-check contract (`WeftHealthCheck`, `Weft.healthChecks`); no Koin, vendor, or platform types.
- `:weft-navigation`: the Navigation 3 host, `WeftNavEntry` feature contract and `WeftNavRoute` registrations, `WeftNavController`, the saved-state configuration builder, and the default transitions; Koin-free, because features and the app aggregate entries.
- `:weft-map`, `:weft-sensor`, and `:weft-game`: namespace projects only; their provider/capability leaves, `:weft-login`, `:weft-push`, and `:weft-bluetooth` are independent publication units. Each implemented leaf exposes a Koin-annotated `WeftContribution`; `:weft-live` follows the same pattern and ships in the coordinated release and BOM with its release gate enabled.
- `:weft-sensor:gps`: native Android and Apple location streams behind the `GpsPlugin` contract. Keep platform permission prompts and app disclosure at the application boundary; Android consumers initialize the application context with `initializeWeftGps(context)` before collecting updates.
- `:weft-game:unity`: Unity engine implementation of the `WeftGameEngine` contract in `:weft-core`, with a reflective `UnityPlayer` adapter on Android, an app-supplied `UnityFrameworkBridge` on iOS, and `Unsupported` surfaces on Desktop and Web; the published artifact links no Unity binary. Apps install one game engine per runtime; see `docs/architecture/games.md`.
- `:weft-game:bevy`: Bevy engine implementation of the `WeftGameEngine` contract in `:weft-core`, with a `SurfaceView`-owned `ANativeWindow` into an app-built `libweft_bevy_runtime.so` on Android and `Unsupported` surfaces on iOS, Desktop, and Web; the published artifact ships no engine binary, and the Rust crate beside it is cross-compiled by `:weft-game:bevy:buildBevyRust` or printed as `SKIP` when the toolchain is absent. Apps install one game engine per runtime; see `docs/architecture/games.md`.
- `:weft-push`: exposes FID-based Firebase registration, a common message processor, and platform notification presentation on Android and iOS; Desktop presents through the host OS presenters with an optional SSE/WebSocket stream, and Web subscribes through a service worker and `PushManager`. See `docs/architecture/push-notifications.md` for each platform's lifecycle boundaries.
- `:weft-ads`: AdMob banner, interstitial, and rewarded formats behind one Compose surface; Android `play-services-ads`, iOS `GoogleMobileAds` through SwiftPM import, an app-supplied Desktop banner provider, and a Web AdSense/HTML slot provider with safe empty slots. The module contributes no plugin: a placement is a UI surface with an app-supplied ID. See `docs/architecture/ads.md`.
- `:weft-bluetooth`: BLE central scanning and GATT communication on Android and iOS; apps own permission prompts, disclosure, and background execution policy. Android consumers initialize the application context with `initializeWeftBluetooth(context)` before scanning. See `docs/architecture/bluetooth.md`.
- `:weft-gradle-plugin`: published as plugin id `run.thespot.weft.verify` in the coordinated release, but excluded from the KMP library BOM; `verifyWeftPlugins` (offline plugin, credential literal, client-secret, Koin contribution binding, and `weft.get(X::class)` lookup check, part of `check`), `verifyWeftAgents` (hierarchical module `AGENTS.md` landmark, part of `check`), `verifyWeftTargets` (declared platform targets, conventions, entry points, and target-scoped HTTP engines, part of `check`), `verifyWeftDependencies` (declared-dependency allowlist, opt-in for `check`), and `verifyWeftHealth` (aggregated credentialed probes, run on request).
- `:weft-webview`: the system web view as a composable (`WeftWebView`) plus observable state, a navigator, callbacks, and keyed view pooling; Android `WebView`, iOS `WKWebView`, Desktop `WKWebView`/WebView2/WebKitGTK through JNA, and a browser frame. It owns no browser binary and contributes no plugin: a screen needs one state per view. See `docs/architecture/webview.md`.
- `:weft-billing`: one `PurchaseManager` over Google Play Billing, StoreKit 2 through the `WeftBillingKit` Swift façade, and a hosted web checkout with callback parsing and server-verification polling for Desktop and Web; the module keeps receipt material for the app server and ships no entitlement logic. See `docs/architecture/billing.md`.
- `:weft-bom`: metadata-only Java Platform that publishes version constraints for `:weft-core`, `:weft-map:kakaomap`, `:weft-map:navermap`, `:weft-sensor:gps`, `:weft-game:unity`, `:weft-game:bevy`, `:weft-webview`, `:weft-login`, `:weft-push`, `:weft-bluetooth`, `:weft-billing`, and `:weft-live` while its release gate is enabled.
- The KMP modules share build conventions. Keep the BOM as version metadata; do not add library-to-library dependencies without a real public API need.
