---
name: weft-scaffold
description: "Generate or extend a reviewable KMP/CMP Weft project layout from a chosen profile. Use after architecture decisions and for any implementation step that adds a module, Koin definitions, the Weft runtime, or startup code, so the DI wiring lands in the annotated pattern rather than a hand-written Koin DSL."
---

# Weft Scaffold

Use the Weft CLI after the UI-sharing shape, backend path, and output location are known. Ask whether the team will operate a separate server: if yes, choose Spring Boot; if no and the app still needs a backend, choose Supabase. Choose client-only only when the app needs no backend at all. Use `cmp-client-only` or `kmp-core-client-only` for those UI shapes. OAuth 2.0 Authorization Code with PKCE is required by Weft for native sign-in; do not treat PKCE itself as requiring a backend. Locate the Weft checkout containing scripts/weft.py: prefer the current workspace root; otherwise use a path explicitly available to the task. If the CLI cannot be found, produce the selected plan and request the Weft checkout path before generating files.

If the checkout is available, consult docs/harness.md, docs/architecture/module-layout.md, and docs/architecture/dependency-policy.md, then:

1. List profiles with `python3 scripts/weft.py profiles`.
2. Choose which platforms the app ships: **Android**, **iOS**, **Desktop JVM**, and/or **Web Wasm** (multi-select; aliases `jvm` for `desktop` and `web` for `wasm`). Default to Android and iOS (`android,ios`) when the user does not choose, and still record the choice in WEFT.md.
3. Print the selected plan with `python3 scripts/weft.py plan --profile <profile-id>` (or `python3 scripts/weft.py plan --profile <profile-id> --targets android,ios,desktop,wasm` to inspect the resolved target plan).
4. Choose exactly one design system and pass it to the generator: `montage`, `material3`, or `miuix`. When the choice is unspecified, the design system defaults to Montage (`:weft-designsystem:montage`).
5. Generate with `python3 scripts/weft.py scaffold --profile <profile-id> --name <kebab-case-name> --output <empty-or-new-path> --design-system <montage|material3|miuix> [--targets android,ios,desktop,wasm]`.
6. Validate with `python3 scripts/weft.py verify --project <generated-path>`, then report generated modules, selected targets, the generated CI workflow, and unresolved choices.

## CI is part of the scaffold contract

A scaffold writes `.github/workflows/verify.yml` and copies the toolkit's Gradle wrapper, so a new app is checked from its first push instead of after someone remembers to add CI. Run the commands below rather than inventing a workflow:

- `./gradlew verifyWeftPlugins verifyWeftDependencies verifyWeftAgents` — the three architecture gates. A failing gate is fixed in the code or answered with the documented reason-marked opt-out; it is never silenced by deleting the workflow.
- one compile check for the cheapest selected target, in the order Desktop JVM (`:desktopApp:compileKotlin`), Web Wasm (`:webApp:compileKotlinWasmJs`), Android (`:androidApp:compileDebugKotlin`). It compiles one app shell and its module graph without assembling, linking, or running tests.

The job runs on `ubuntu-latest` with Temurin 17, triggers on `main` pushes, pull requests, and manual dispatch, holds `contents: read`, and installs the Android SDK platform the build declares (the Android KMP library plugin is on every module). Apple framework linking and Kotlin/Native Apple compilation need a macOS runner, so they stay opt-in and out of the pull-request job; an app that selects only `ios` starts with the gates and a comment saying so. `WEFT.md` records `ci_workflow:` and `ci_compile:`, and `verify --project` fails when the recorded workflow is missing or no longer runs all three gates.

Keep the workflow in step with the app: when a target is added after scaffolding, update the compile step, the Android SDK step, and `targets:` in `WEFT.md` in the same change.

## Target selection

Select the platform targets explicitly before running `scaffold`:

- **Android** (`android`): adds `androidApp/` (`AndroidManifest.xml`, `MainActivity.kt` with `setContent`), `androidMain` source sets, `weft.target-android`, and `ktor-client-okhttp` in `core/network`.
- **iOS** (`ios`): adds the `iosApp/` Swift bootstrap (`iOSApp.swift` with `ComposeUIViewController` and `ContentView.swift`), `iosMain` source sets, `weft.target-ios`, and `ktor-client-darwin` in `core/network`.
- **Desktop JVM** (`desktop`, alias `jvm`): adds `desktopApp/` (Compose for Desktop `application { mainClass }` and `fun main(`), `jvmMain` source sets, `weft.target-desktop`, and `ktor-client-cio` in `core/network`.
- **Web Wasm** (`wasm`, alias `web`): adds `webApp/` (`ComposeViewport` in `Main.kt` and `index.html`), `wasmJsMain` source sets, `weft.target-wasm`, and `ktor-client-js` in `core/network`.

For Web Wasm, keep `wasmJs()` without a browser test environment (`browser()`/`nodejs()`), because enabling one injects project repositories and fails `FAIL_ON_PROJECT_REPOS`. The generated catalog also keeps `compose-components-resources` on the `compose` version (1.12 or newer) and the Web shell declares that alias: an older reader dereferences `wasmExports`, which the Kotlin 2.5.0 Web glue no longer defines, so the page would stay blank. Run `python3 scripts/verify_compose_resources.py` (the scaffold writes it) or `python3 scripts/weft.py verify --project <path>` before a Web release, and on Weft 0.9.1 or newer delete any hand-written `wasmExports` shim left in `Main.kt` from 0.9.0.

For iOS, Compose Multiplatform resources (such as Montage's Pretendard fonts and vector icons) must land in `<App>.app/compose-resources/`. Standard Xcode builds populate that directory automatically when `org.jetbrains.compose` is applied and the Build Phase runs `syncComposeResourcesForIos`. When assembling a simulator `.app` bundle directly from a Kotlin/Native `binaries.executable` without an Xcode project (as in `demo/iosApp`), apply `org.jetbrains.compose` on the iOS app module and copy `iosSimulatorArm64AggregateResources` into `compose-resources/` inside the bundle; otherwise the app builds and signs cleanly but crashes on first composition with `MissingResourceException`.

A project scaffolded for one target set is extended by scaffolding the missing platform separately: the scaffold refuses a non-empty output directory, so extend the existing module tree by hand or scaffold the new shell into the existing build before adding it to `settings.gradle.kts` and updating `targets:` in `WEFT.md`.

The generated client layout uses top-level `core/<capability>` and `feature/<capability>` modules without a shared/ wrapper. It includes the app shells `androidApp/`, `iosApp/`, and `build-logic/`; CMP profiles use `composeApp/`, while KMP-core profiles use `feature/home` as the presentation module and composition root.

The scaffold writes a hierarchical AGENTS.md landmark: a project-root `AGENTS.md` that maps every module, and one `AGENTS.md` inside each generated module directory that links up to it and states the module's role, entry points, dependencies, rules, and verification command. Keep those landmarks current as you implement the build and features, and never replace a module document with a placeholder: `verifyWeftAgents` fails a Weft build whose module document is missing, does not name its module, or has no landmark sections. The rule is there so an agent reads one module's map instead of the whole repository.

The generator refuses non-empty output directories. Do not delete or overwrite existing project content to make generation succeed.

The generated WEFT.md records the backend path, PKCE auth flow, required Ktor Client/Ktorfit/Kotlin Serialization stack, the single Weft design system as `design_system: <montage|material3|miuix>`, Koin Annotations composition root, `navigation: nav3-koin-getall` (Navigation 3 with `weft-navigation`, a feature `@Factory` `WeftNavEntry`, and `getAll<WeftNavEntry>()`), multi-project Gradle layout, included `build-logic`, strict dependency policy, top-level module layout, and `ios_implementation: kotlin-first`. The default design system is montage: use it whenever the choice is unspecified, and use material3 or miuix only when the user picks that visual language. Exactly one design system is allowed, so declare one `:weft-designsystem:*` leaf and install its plugin once; app and feature modules never depend on or import montage-kmp, Compose Material/Material3, or MIUIX directly, because that is a policy violation. A module that declares Compose UI foundations also declares its one design system. A client-only record uses `backend: none` and `module_layout: top-level-core-feature`, and its project contains no server or Supabase module.

## Wire dependency injection and the Weft runtime

Use the annotated composition root and contribution-built runtime:

```kotlin
@Module
@ComponentScan
@Configuration
class AppWeftModule {
    @Single
    fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)

    @Single(binds = [WeftContribution::class])
    fun gpsContribution(): GpsWeftContribution = GpsWeftContribution()
}

@KoinApplication
class AppKoinApplication

startKoin<AppKoinApplication> {
    properties(mapOf("weft.kakaoMap.nativeAppKey" to kakaoNativeAppKey))
}
```

Koin Annotations is the only accepted graph: use `@Module`, `@ComponentScan`, and `@Configuration` on module classes, `@Single` or `@Factory` on definitions, and constructor injection. Do not build a graph with `module { ... }`, `singleOf(...)`, `factoryOf(...)`, or `startKoin { modules(...) }`; the Koin Compiler Plugin assembles the annotated graph.

Build `Weft` from capability contributions with `Weft(getAll<WeftContribution>())` or the `@Single` definition above. Capability modules own plugin registration and read credentials from Koin properties. Give every contribution its own distinct concrete type and expose `WeftContribution` with `binds = [WeftContribution::class]`; two `@Single` definitions that both return `WeftContribution` without a qualifier overwrite each other in Koin's registry and crash the app at first use, and `verifyWeftPlugins` rejects it. A runtime-only configuration may keep one `Weft { install(...) }` factory with `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`. A runtime-only DSL module with no annotation equivalent requires `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>`. A deliberate shared binding or a contribution kept outside aggregation needs `// WEFT_ALLOW_SHARED_BINDING: <reason>` or `// WEFT_ALLOW_DETACHED_CONTRIBUTION: <reason>`. These file-level markers need a written reason and are accepted by `verifyWeftPlugins`.

Add the startup smoke test to the composition root as part of the scaffold work: start the real Koin application, resolve `Weft`, and resolve every installed plugin type and `WeftNavEntry`. It is the only check that proves the contributions reached `Weft(...)`; the source scan cannot. The template is in [startup-smoke-test.md](references/startup-smoke-test.md).

The `build-logic` conventions apply `io.insert-koin.compiler.plugin` (not the deprecated KSP processor) and the `weft.*` conventions. Product Koin coordinates stay in the presentation module, and the `gradle/libs.versions.toml` `koin-*` aliases are the only source of versions.

Preview every UI composable. The structural scaffold only creates source-set placeholders, so when you implement a screen on top of it, add a `@Preview @Composable` function with deterministic sample data for every concrete `@Composable` in scanned sources because the scanner cannot infer which composables render UI; `verifyWeftPlugins` fails when that coverage is missing. A non-previewable adapter uses a function-level `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` with an adjacent reason comment.

Implement app navigation with Navigation 3: add `run.thespot.weft:weft-navigation` to the presentation module, declare `@Serializable` routes and a `@Factory` `WeftNavEntry` per feature, and collect them in the host with `getAll<WeftNavEntry>()`. Keep the `WeftNavTransitions` defaults for push, pop, and predictive back.

Keep app startup, `UIApplicationDelegate`-level behavior, screens, state, and business logic in Kotlin. Swift app code is limited to an Xcode bootstrap/forwarder, widgets/extensions, or the narrow Objective-C-visible SwiftPM SDK façade. Do not replace required libraries or add one-off dependencies. Use `supabase/` for Supabase project configuration, migrations, RLS policies, and Edge Functions; keep credentials in ignored local files or deployment secret storage. The current generator creates module directories, source-set placeholders, module READMEs, the GitHub Actions workflow, a copied Gradle wrapper, and WEFT.md. It does not pin tool versions, write Gradle convention plugins or Xcode projects, or claim the project builds. If the user asks for a complete app, continue from the structural scaffold by implementing and validating the build files, required conventions, app features, and Android/iOS builds; do not stop after making directories. Do not publish artifacts, create remote repositories, or add credentials as part of scaffolding.
