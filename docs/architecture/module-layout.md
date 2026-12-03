# Module layout

Split modules by ownership and change boundary, not by platform name alone. Do not create a Gradle module just to move one file.

## Required app build structure

Every Weft app is a multi-project Gradle build with the selected platform app shells (`androidApp/`, `iosApp/`, `desktopApp/`, `webApp/`), optional `composeApp/`, top-level `core/<capability>/` and `feature/<capability>/` modules, and an included `build-logic/` build. The client module paths map directly to Gradle projects `:core:<capability>` and `:feature:<capability>`. A `shared/` wrapper directory is not part of the Weft app layout.

Only backend profiles add a backend boundary: Spring Boot profiles use `serverApp/` and `server/feature/<capability>/`; Supabase profiles use `supabase/`. Client-only profiles add neither. Keep dependency versions in the root `gradle/libs.versions.toml`. Add each Gradle project through `settings.gradle.kts`, and apply a `weft.*` convention plugin in every Gradle project module. Do not place app modules in one monolithic Gradle project or repeat toolchain configuration across modules.

The common client structure is:

~~~text
androidApp/                 # Android application, entry Activity, manifest, variants, signing (android target)
iosApp/                     # Xcode project and thin Swift bootstrap into Kotlin (ios target)
desktopApp/                 # Desktop JVM entry point, Compose for Desktop window host, mainClass (desktop target)
webApp/                     # Web Wasm entry point, index.html, ComposeViewport bootstrap (wasm target)
composeApp/                 # CMP shared Compose root and target source sets; optional
core/
  network/                  # Ktor/Ktorfit contracts and per-target HTTP adapters (commonMain + selected targets)
feature/
  home/                     # first capability feature and profile-owned UI/composition root for KMP-core
build-logic/                # included build providing versioned weft.* and weft.target-* conventions
serverApp/                  # Spring Boot application; Spring profiles only
server/feature/catalog/     # server capability; Spring profiles only
supabase/                   # Supabase project boundary; Supabase profiles only
~~~

The client modules are top-level `:core:<capability>` and `:feature:<capability>` projects. A `shared/` wrapper directory is not part of the Weft layout.

## KMP core with Kotlin platform UI

KMP-core profiles omit `composeApp/`. They use `core/network/` for Ktor Client/Ktorfit contracts and adapters and `feature/home/` for the first capability, Kotlin UI, and Koin composition root. Android and iOS product UI, startup policy, and lifecycle behavior remain Kotlin-owned in their respective app implementations; Swift is a thin Xcode bootstrap except for approved widgets/extensions or an Objective-C-visible SDK façade.

`commonMain` uses Kotlin standard APIs and allowlisted multiplatform libraries. Per-target source sets on KMP modules match the selected targets: `androidMain` for Android SDK adapters, `iosMain` for Apple SDK integrations or SwiftPM bridges, `jvmMain` for Desktop JVM adapters, and `wasmJsMain` for Web Wasm browser adapters. Keep Android framework types out of common contracts.

## Compose Multiplatform shared UI

CMP profiles add `composeApp/` and place the shared Compose root, client composition, Weft design-system UI, and iOS framework target there. The KMP feature modules remain top-level `feature/<capability>/` projects, alongside `core/<capability>/` modules.

- `androidApp/` owns the `com.android.application` configuration, entry Activity, manifest, variants, and signing when `android` is selected.
- `desktopApp/` owns the Desktop JVM Compose entry point (`application { mainClass }` and `fun main(`) when `desktop` is selected.
- `webApp/` owns the Web Wasm browser host page (`index.html`) and `ComposeViewport` bootstrap when `wasm` is selected.
- `composeApp/` owns the shared Compose entry point, client composition, and selected KMP target source sets (`commonMain`, plus `androidMain`, `iosMain`, `jvmMain`, and/or `wasmJsMain`).
- `core/<capability>/` owns shared client contracts and per-target adapters for networking, storage, and platform services.
- `feature/<capability>/` owns contracts and behavior organized by capability across `commonMain` and selected target source sets.
- `iosApp/` owns Xcode settings and a minimal Swift bootstrap/forwarder when `ios` is selected. Product UI, startup policy, and app lifecycle behavior belong in Kotlin.

For AGP 9+, do not apply the Android application plugin and KMP Android library configuration to the same module. Use `com.android.kotlin.multiplatform.library` for a KMP Android target such as `composeApp`, and keep `androidApp` as a separate `com.android.application` module. The default Weft profile places the app entry Activity and manifest in the Android shell. If an existing project places them in the KMP library's Android source set, validate manifest merging and install/build behavior in CI and record the decision.

## Weft bridge-library workspace example

The repository's reusable bridge libraries are split by published capability, with provider leaves nested below a namespace when multiple providers may exist:

~~~text
weft-core/                  # provider-neutral contracts and Compose APIs
weft-map/                   # Gradle namespace only; no artifact of its own
  kakaomap/                 # :weft-map:kakaomap -> weft-kakaomap
    src/commonMain/         # Kakao configuration and common binding
    src/androidMain/        # Kakao Android SDK adapter
    src/iosMain/            # Kakao SwiftPM import and Kotlin/Native adapter
  navermap/                 # :weft-map:navermap -> weft-navermap
    src/commonMain/         # Naver configuration and common binding
    src/androidMain/        # Naver Android SDK adapter
    src/iosMain/            # Naver SwiftPM import and Kotlin/Native adapter
weft-sensor/                # Gradle namespace only; no artifact of its own
  gps/                      # :weft-sensor:gps -> weft-gps
    src/commonMain/         # GPS contract, location model, and plugin registration
    src/androidMain/        # Android LocationManager adapter
    src/iosMain/            # Apple Core Location adapter
weft-navigation/            # Navigation 3 host, feature entry contract, controller, transitions
weft-login/                 # separate capability leaf
weft-push/                  # separate capability leaf
weft-bluetooth/             # BLE central and GATT capability leaf
weft-bom/                   # version constraints for published leaves
~~~

The namespace parents keep provider-specific dependencies and release boundaries in independent leaf modules. `:weft-core` owns shared map models and Compose content; native SDK types remain in their platform source sets. Kakao and Naver are independent provider leaves that both implement the same `MapPlugin` slot, so an application selects exactly one provider per `Weft` runtime. The GPS sensor contract and native location adapters live in `:weft-sensor:gps`; each future sensor leaf can add its own dependency and register its own capability alongside GPS. The Kakao leaf's Android consumer configures Kakao's Maven repository, while the Naver leaf uses `https://repository.map.naver.com/archive/maven`; their iOS builds use their locked SwiftPM dependencies. Naver's dynamic KMP framework and official dynamic XCFramework must be validated by a separate iOS consumer before release.

`:weft-navigation` is the shared navigation artifact: the `WeftNavEntry` contract, `WeftNavHost`, `WeftNavController`, the route serialization configuration, and the default transitions. Feature modules contribute `@Factory` entries and the app host collects them with `koin.getAll<WeftNavEntry>()`; see [Navigation 3 and transition policy](navigation.md).

`:weft-bluetooth` is a separate BLE central capability. It owns scanning and GATT connections on Android and iOS; permission prompts, manifests, and background policy stay with the app.

## Supabase backend boundary

Supabase profiles keep deployment configuration outside Gradle application modules:

~~~text
supabase/
  config.toml
  migrations/
  functions/<function>/
~~~

Database policies and migrations are reviewed and deployed with the Supabase CLI. Edge Functions own trusted server-side work that needs secret keys. Local environment files and production secrets are provisioned outside tracked source. App modules use `weft-login` and approved Ktor/Ktorfit APIs; they do not add the Supabase SDK directly under the strict application dependency policy.

## Spring Boot backend

Spring profiles use the following server boundary with either UI-sharing shape:

~~~text
androidApp/
iosApp/
composeApp/                  # CMP profiles only
core/<capability>/
feature/<capability>/        # common client contracts and features
serverApp/                   # Spring Boot application, configuration, and wiring
server/feature/<capability>/ # server use cases, persistence, and HTTP adapters
~~~

The Spring profile owns the backend path. It may use Spring Authorization Server with PKCE or validate tokens from a separately operated PKCE-capable OIDC issuer; record which system issues and validates tokens.

- Add a JVM target to client contracts only when the server benefits from consuming them.
- Apply Spring Boot entry-point and plugin configuration in the non-KMP `serverApp` module.
- Keep API models separate from database entities. API, persistence, and UI models need not be one-to-one.
- Keep Spring annotations, R2DBC, and server configuration within the JVM boundary.

## Dependency direction

~~~text
androidApp ─┐
iosApp ─────┼─> composeApp (CMP profile only)
            └─> :feature:<capability> ─> :core:<capability>
serverApp ─────> JVM-compatible client contracts (when selected)
~~~

UI modules consume feature and client contracts instead of calling platform SDKs directly. Platform implementations sit behind public common contracts. App targets use only the [approved dependency allowlist](dependency-policy.md).

## Module AGENTS.md landmarks

Every module keeps a small `AGENTS.md` of its own, under a project-root `AGENTS.md` that maps all
modules. The root document answers "which module owns this?" and the module document answers "what is
this module, where do I start, and what may I touch?" A module document names the module in its `# `
title and states its role, entry points and public API, dependencies and hierarchy (a working link to
the parent `AGENTS.md` counts), module rules, and verification commands. Keep it short: its purpose is
to let an agent load one module's map instead of the whole repository, which keeps context and tokens
on the work.

A new module is added together with its landmark. `verifyWeftAgents` (part of `check`) fails a build
whose module document is missing, does not name the module, is a placeholder, points at a missing
`AGENTS.md`, or lacks a section; `python3 scripts/weft.py verify` applies the same rule to this
repository and to generated projects.

## When to create a module

Create a module when at least one of these is true:

- It requires a different platform target or Gradle plugin.
- Its public API and dependency direction need an enforceable boundary.
- It can be tested, released, or reused independently.
- It has a measurable build-parallelism or team-ownership benefit.

Start with the app shells, `core/<capability>`, and `feature/<capability>`, then add the selected backend boundary when the profile has one. Do not optimize for module count.
