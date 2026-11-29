# Module layout

Split modules by ownership and change boundary, not by platform name alone. Do not create a Gradle module just to move one file.

## Required app build structure

Every Weft app is a multi-project Gradle build with separate platform shells, shared core and feature modules, and an included `build-logic` build. Keep dependency versions in the root `gradle/libs.versions.toml`. Add each KMP/Compose/backend project through `settings.gradle.kts`, and apply a `weft.*` convention plugin in every Gradle project module. Do not place app modules in one monolithic Gradle project or repeat toolchain configuration across modules.

The shared core module owns Ktor Client and Ktorfit APIs. CMP apps place their runtime composition root and Montage UI in `composeApp`; KMP-core apps place Kotlin UI and the composition root in `shared/feature`. Both profiles use annotated Koin definitions and assemble them at the app entry point. The platform shells depend on the shared application modules and keep only platform startup, manifest, signing, and Xcode bootstrap concerns.

Convention plugins standardize Kotlin/KMP and Compose compiler setup, Ktorfit and KSP integration, Koin Compiler Plugin setup, test defaults, and Android configuration. Declare Montage, Ktorfit, Ktor, and Koin libraries in their owning modules' dependency blocks; the convention build must not hide product dependencies.

## KMP core with Kotlin platform UI

~~~text
androidApp/                 # Android application, entry Activity, manifest, variants, signing
iosApp/                     # Xcode project and thin Swift bootstrap into Kotlin
shared/
  core/<capability>/        # network, persistence, settings, logging adapters
  feature/<capability>/     # common contracts/use cases, Kotlin UI, and platform implementations
~~~

commonMain uses Kotlin standard APIs and allowlisted multiplatform libraries. Android SDK implementations belong in androidMain; Apple SDK integrations belong in iosMain or an explicitly declared SwiftPM bridge. Product UI and app lifecycle behavior stay in Kotlin; a profile without shared UI still keeps its platform-specific UI in Kotlin.

## CMP shared UI

~~~text
androidApp/                 # Android app shell
iosApp/                     # Xcode host and minimal Swift bootstrap
composeApp/                 # KMP Android library, shared Compose root, iOS framework target
shared/
  core/<capability>/
  feature/<capability>/
~~~

- androidApp owns the com.android.application configuration, entry Activity, manifest, variants, and signing.
- composeApp owns the Android KMP library target, shared Compose entry point, client composition, and iOS framework target.
- shared/core owns shared client contracts and adapters for networking, storage, and platform services.
- shared/feature owns contracts and behavior organized by capability.
- iosApp owns Xcode settings and a minimal Swift bootstrap/forwarder. Product UI, startup policy, and app lifecycle behavior belong in Kotlin.

For AGP 9+, do not apply the Android application plugin and KMP Android library configuration to the same module. Use com.android.kotlin.multiplatform.library for a KMP Android target such as composeApp, and keep androidApp as a separate com.android.application module. The default Weft profile places the app entry Activity and manifest in the Android shell. If an existing project places them in the KMP library's Android source set, validate manifest merging and install/build behavior in CI and record the decision.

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
weft-login/                 # separate capability leaf
weft-push/                  # separate capability leaf
weft-bluetooth/             # BLE central and GATT capability leaf
weft-bom/                   # version constraints for published leaves
~~~

The namespace parents keep provider-specific dependencies and release boundaries in independent leaf modules. `:weft-core` owns shared map models and Compose content; native SDK types remain in their platform source sets. Kakao and Naver are independent provider leaves that both implement the same `MapPlugin` slot, so an application selects exactly one provider per `Weft` runtime. The GPS sensor contract and native location adapters live in `:weft-sensor:gps`; each future sensor leaf can add its own dependency and register its own capability alongside GPS. The Kakao leaf's Android consumer configures Kakao's Maven repository, while the Naver leaf uses `https://repository.map.naver.com/archive/maven`; their iOS builds use their locked SwiftPM dependencies. Naver's dynamic KMP framework and official dynamic XCFramework must be validated by a separate iOS consumer before release.

`:weft-bluetooth` is a separate BLE central capability. It owns scanning and GATT connections on Android and iOS; permission prompts, manifests, and background policy stay with the app.

## Supabase backend boundary

Both UI-sharing profiles can use Supabase. Keep its deployment configuration outside Gradle application modules:

~~~text
supabase/
  config.toml
  migrations/
  functions/<function>/
~~~

Database policies and migrations are reviewed and deployed with the Supabase CLI. Edge Functions own trusted server-side work that needs secret keys. Local environment files and production secrets are provisioned outside tracked source. App modules use `weft-login` and approved Ktor/Ktorfit APIs; they do not add the Supabase SDK directly under the strict application dependency policy.

## Spring Boot backend

For a CMP app, use the layout below. For a KMP-core app, omit `composeApp/`; keep the platform UI in the Kotlin-owned Android and iOS app implementations while retaining `shared/core/`, `shared/feature/`, `serverApp/`, and `server/feature/`.

~~~text
androidApp/
iosApp/
composeApp/
shared/
  core/<capability>/
  feature/<capability>/     # common client models/contracts when useful
serverApp/                  # Spring Boot application, configuration, and wiring
server/
  feature/<capability>/     # server use cases, persistence, and HTTP adapters
~~~

The Spring profile owns the backend path. It may use Spring Authorization Server with PKCE or validate tokens from a separately operated PKCE-capable OIDC issuer; record which system issues and validates tokens.

- Add a JVM target to shared contracts only when the server benefits from consuming them.
- Apply Spring Boot entry-point and plugin configuration in the non-KMP serverApp module.
- Keep API models separate from database entities. API, persistence, and UI models need not be one-to-one.
- Keep Spring annotations, R2DBC, and server configuration within the JVM boundary.

## Dependency direction

~~~text
androidApp ─┐
iosApp ─────┼─> composeApp (CMP profile only)
            └─> shared feature/core contracts
serverApp ─────> shared JVM-compatible contracts (when selected)
~~~

UI modules consume feature and client contracts instead of calling platform SDKs directly. Platform implementations sit behind public common contracts. App targets use only the [approved dependency allowlist](dependency-policy.md).

## When to create a module

Create a module when at least one of these is true:

- It requires a different platform target or Gradle plugin.
- Its public API and dependency direction need an enforceable boundary.
- It can be tested, released, or reused independently.
- It has a measurable build-parallelism or team-ownership benefit.

Start with app, core, feature, and the selected backend boundary. A Weft app profile always selects Spring Boot or Supabase. Do not optimize for module count.
