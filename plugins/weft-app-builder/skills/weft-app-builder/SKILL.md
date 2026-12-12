---
name: weft-app-builder
description: "Design, scaffold, implement, or review KMP/CMP apps using Weft's required architecture. Use for Weft app work; do not use for unrelated Kotlin tasks."
---

# Weft App Builder

Help create and maintain Kotlin Multiplatform and Compose Multiplatform apps using Weft's shared quality baseline. This skill covers product architecture, structural scaffolding, complete app implementation, and review.

## Route the request

- For architecture-only work, return the chosen profile, module ownership, dependencies, unresolved product decisions, and compatibility questions without changing files.
- For scaffold-only work, use the Weft CLI when it is available and state clearly that its current output is structural. A scaffold writes `.github/workflows/verify.yml` and copies the Gradle wrapper, so `verifyWeftPlugins`, `verifyWeftDependencies`, and `verifyWeftAgents` plus one compile check run from the first push; keep that workflow in step when the app's targets or toolchain change, and fix a failing gate rather than deleting it.
- When asked to build a working app, continue beyond a structural scaffold: implement the Gradle and Xcode setup, app flows, and required libraries, then validate the requested Android and iOS behavior.
- For review, inspect the project against the required stack and the nearest `AGENTS.md` before reporting gaps. Every module keeps its own hierarchical AGENTS.md landmark; a missing or placeholder module document is a blocking gap that `verifyWeftAgents` reports.

## Make the architecture decision

Identify target platforms, UI-sharing needs, native SDK requirements, and backend ownership. Weft app profiles offer Spring Boot, Supabase, and client-only. Ask whether the team will operate a separate server when that is unknown: choose Spring Boot if yes; if no, choose Supabase when a backend is needed. Choose client-only when the app needs no backend at all. Client-only uses device-local state, generates no Weft-operated backend, and may call external services the team already depends on. Use OAuth 2.0 Authorization Code with PKCE for native sign-in; explain that PKCE itself does not require an application backend.

Client modules live in top-level `core/<capability>` and `feature/<capability>` namespaces mapped to `:core:<capability>` and `:feature:<capability>` Gradle projects, with no `shared/` wrapper directory. CMP profiles put shared UI and the Koin graph in `composeApp`; KMP-core profiles put Kotlin UI and the graph in `feature/home`. Keep `androidApp/`, `iosApp/`, optional `composeApp/`, and `build-logic/` as the app shells and included conventions.

Use the module ownership and library baseline in [the required stack reference](references/required-stack.md). If working in the Weft repository, read its current `AGENTS.md`, `docs/architecture/project-shapes.md`, `docs/architecture/module-layout.md`, `docs/architecture/dependency-policy.md`, and `docs/architecture/toolchain-policy.md`; those repository documents are authoritative when they have evolved beyond this packaged summary.

## Implement the required baseline

- Keep Ktor Client, Ktorfit, Kotlin Serialization, and platform engines in `core/network`.
- Use Koin Annotations and its Compiler Plugin at the app composition root. Keep `:weft-core` independent of Koin and aggregate `WeftContribution` values in the app. Declare the annotated graph and contribution-built runtime as follows:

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

  Use `@Module`, `@ComponentScan`, and `@Configuration` on the module class, `@Single` or `@Factory` on definitions, and constructor injection. Never build the graph with `module { single { ... } }`, `factory { ... }`, `singleOf(...)`, `factoryOf(...)`, `scoped(...)`, or `startKoin { modules(module { ... }) }`. Never enumerate plugins in app code with `Weft { install(...) }`; use `Weft(getAll<WeftContribution>())` or the `@Single` definition above.

  Give every contribution its own distinct concrete type bound with `binds = [WeftContribution::class]`. Two definitions that both return `WeftContribution` without a qualifier overwrite each other in Koin's registry: the app compiles, Koin's graph check stays quiet, and the app dies at first use with `MissingWeftPluginException`. Resolve plugins with `weft.get<XPlugin>()` or `weft.get(XPlugin::class)` and make sure an install or a published contribution backs every type; `verifyWeftPlugins` reports a shared binding, a detached contribution, and a lookup with no installation. Add a startup smoke test that starts the real Koin application and resolves every installed plugin and `WeftNavEntry`.

  A configuration that genuinely exists only at runtime may keep one manual factory with `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`. A runtime-only DSL module with no annotation equivalent requires `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>`. An intentional shared binding or a contribution kept outside aggregation needs `// WEFT_ALLOW_SHARED_BINDING: <reason>` or `// WEFT_ALLOW_DETACHED_CONTRIBUTION: <reason>`. These markers are file-level and need a written reason; they are the only accepted opt-outs.
- Install exactly one Weft design system: `:weft-designsystem:montage` (the default when the choice is unspecified), `:weft-designsystem:material3`, or `:weft-designsystem:miuix`. Two leaves or a second `install(...)` fail the dependency and plugin checks and the runtime rejects it with `DuplicateWeftPluginException`. Write screens against the `Weft*` components and `WeftTheme` tokens from `:weft-core`; declaring or importing montage-kmp, Compose Material/Material3, or MIUIX directly in an app or feature module is a policy violation. Add a missing component to `:weft-core` and every design-system leaf through a policy change, never an app workaround.
- Use Navigation 3 (`nav3`) with `run.thespot.weft:weft-navigation`: each feature module declares `@Serializable` `NavKey` routes and a `@Factory` `WeftNavEntry`, and the presentation module collects them with `koin.getAll<WeftNavEntry>()` before rendering `WeftNavHost`. Keep the `WeftNavTransitions` push, pop, and predictive defaults; do not add a second navigation library.
- Use a Gradle multi-project build, a central `gradle/libs.versions.toml`, an included `build-logic`, and a `weft.*` convention plugin for every Gradle project module.
- Keep product dependencies declared in the module that uses them. App conventions enable the Weft dependency verifier by default. Do not add an unapproved one-off dependency or silently replace a required library.
- Give every module a hierarchical AGENTS.md landmark: the project root maps the modules, and each module directory keeps a short `AGENTS.md` naming the module and stating its role, entry points and public API, dependencies and hierarchy, module rules, and verification commands. `verifyWeftAgents` fails the build when a module document is missing or a placeholder.
- Give the app a real launcher icon before calling it build-ready: generate the Android adaptive layers, the iOS `AppIcon.appiconset`, and the Desktop/Web icons with `run-spot/iconkit-cli`, commit them in the app shells, and reference them from the manifest and the iOS target. When the Weft checkout is available, `skills/weft-icon/SKILL.md` is the full guide; the generator is a dev-time CLI and never an app dependency.
- Fetch real CC0 3D, 2D, FX, and audio assets with `run-spot/assetkit-cli` instead of inventing placeholder art, inspect a model's nodes and metre size before binding it, and keep the files in the app shell that owns the platform's resources. When the Weft checkout is available, `skills/assetkit/SKILL.md` is the full guide; the CLI is a dev-time tool and never an app dependency.
- Build at least one release variant with `isMinifyEnabled = true` and `isShrinkResources = true` before calling the app shippable, and keep the keeps in the app module: the app's own `proguard-rules.pro`, the app's Unity export or Bevy runtime rules, and the rules the installed capabilities need for members reached by name. When the Weft checkout is available, `skills/weft-r8/SKILL.md` is the full guide; a release that only compiled is reported as compiled, not as verified.
- Keep Android framework types out of `commonMain`. Keep app startup, UI, and business behavior in Kotlin; use Swift only for a thin Xcode bootstrap, widgets/extensions, or an approved SDK façade.

Select versions as one compatibility tuple from current official Kotlin, Gradle, AGP, Compose Multiplatform, KSP, Ktorfit, Koin, the selected design system library, and Xcode documentation. Record the source and review date. Treat a tuple as supported only after Android and iOS CI verifies it; when an incompatibility blocks progress, report it and choose a compatible tuple instead of swapping libraries without agreement.

## Build screen UI

Author `DESIGN.md` at the app root before writing screen UI: record the visual direction and light/dark preference, the semantic colour roles, the type hierarchy, the spacing rhythm, the component patterns, and the screen guardrails in Google's `DESIGN.md` format mapped to `WeftTheme` tokens, and lint it with `npx --yes @google/design.md lint DESIGN.md`. When the Weft checkout is available, `skills/weft-design-spec/SKILL.md` is the full guide; the linter is a dev-time CLI and never an app dependency.

Write every screen against the `:weft-core` design-system contract, never a provider component: read `WeftTheme` tokens from `LocalWeftTheme`, and compose `WeftText` (with `WeftTextRole.Amount` for a figure), `WeftAnnotatedText`, `WeftButton` (including `WeftButtonVariant.Glass`), `WeftTextField`, `WeftSwitch`, `WeftCard`, `WeftTopBar` (and its `WeftTopBarItem`/`WeftMenuItem` data form), `WeftDivider`, `WeftSurface`, `WeftListItem`, `WeftChip`, `WeftSegmentedControl`, `WeftSlider`, `WeftSkeleton`, `WeftStateView`, `WeftBottomNavigation`, `WeftScaffold`, `WeftPersistentSheet`, `WeftBottomSheet`, `WeftActionSheet`, `WeftDialog`, `WeftAlertDialog`/`WeftConfirmDialog`, and `WeftSnackbarHost`. A row, a chip, a skeleton, a state view, a bottom bar, and a persistent sheet are components: do not hand-draw the row's inset, the chip's press state, or a tabular figure. The design system is one of `:weft-designsystem:montage` (defaults to Montage when the choice is unspecified), `:weft-designsystem:material3`, or `:weft-designsystem:miuix`, and exactly one design system is installed.

The screen frame owns the window insets. Call `enableEdgeToEdge()` in the Android activity before `setContent`, render each screen in `WeftScaffold` with its default `contentWindowInsets = WindowInsets.safeDrawing` (Android status bar, display cutout, gesture bar, and iOS safe area), and apply the `innerPadding` it passes to the content root. Use `Modifier.imePadding()` on keyboard-covered input and `Modifier.navigationBarsPadding()` on a bar the screen composes itself (only `WeftBottomNavigation` draws that inset itself), and apply the `innerPadding` bottom with it: a `bottomBar` sits on the window edge and the content carries the bar's height. Keep every screen scrollable: never stack a tall or expandable card in a non-scrolling `Column` above a `LazyColumn(Modifier.weight(1f))`; give a mixed card-and-list screen one root `LazyColumn` and a fixed or settings screen a `Column` with `Modifier.verticalScroll(rememberScrollState())`. When the Weft checkout is available, `skills/weft-ui/SKILL.md` is the full screen-UI guide; follow it before writing any `@Composable`. For a Korean-market app, `skills/weft-product-research/SKILL.md` researches the domain's obligations and benchmark before any structure is chosen, and `skills/weft-korean-ui/SKILL.md` then decides the screen structure, the CTA and overlay choice, and how Korean amounts and particles render (`AnnotatedString`, `tnum`), and it links the `weft-ui` rules instead of restating them.

## Preview every UI composable

Preview every UI composable as part of the definition of done. Because the offline source scanner cannot infer whether a composable renders UI, it requires coverage for every concrete `@Composable` in scanned sources.

- Add a `@Preview @Composable` function beside the composable, or in a `*Preview.kt` file in the same scanned source set, and call the target directly. A parameterized screen or component gets a wrapper that supplies deterministic fake state, fake Weft capabilities, and sample data; preview code never calls the network, reads production credentials, or depends on the current time or device state.
- Use the canonical annotation imports `androidx.compose.runtime.Composable` and `androidx.compose.ui.tooling.preview.Preview` (or the Compose Multiplatform `org.jetbrains.compose.ui.tooling.preview.Preview`). The scanner understands those identities, direct import aliases of them, and source `typealias` chains that resolve to them; an external library typealias is outside its guarantee, so write the canonical import.
- Put shared previews in `commonMain`. When the Compose tooling requires Android classes, keep that preview in `androidMain` or the Android test source set and keep preview-only dependencies out of `iosMain`.
- A composable that cannot render in a preview, such as a platform adapter or an SDK bridge, carries `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` on that function only, with `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` on the line directly above it. A blank line or another comment in between invalidates the suppression, and a file-level or class-level suppression never applies.

The scanner verifies annotation and direct-call structure only. It does not prove that sample data is fake or that a preview avoids credentials, network, clock, or device state; enforce those rules during authoring and review.

## Validate the claim

Follow the repository's validation instructions. For a complete app request, verify the Android and iOS builds, Ktorfit generation, Koin graph compilation, and visible design-system UI on a device with the status bar and gesture bar visible before calling the app build-ready. Run `./gradlew verifyWeftPlugins` (it also runs with `check`) and confirm it reports the preview count instead of missing previews. A structural scaffold, plan, or successful single-platform build is not evidence that the full app is ready. Separate verified behavior from unresolved external services, credentials, devices, and store-release steps.

Do not publish artifacts, create remote repositories, change account settings, or provision production credentials unless the user explicitly requests that operation.
