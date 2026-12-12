# Project harness

The Weft harness converts a selected architecture profile into a reviewable project layout and checks for missing or inconsistent structure.

## Current commands

- profiles: list available profiles and descriptions.
- plan: print a profile's modules, selected targets (`--targets`), and intent without writing files.
- scaffold: create WEFT.md, a project README, module READMEs, module `AGENTS.md` landmarks, `settings.gradle.kts`, `gradle/libs.versions.toml`, `build-logic` conventions, per-module build files, the selected app shells and entry points, the Gradle wrapper, and `.github/workflows/verify.yml` (`--targets`, `--design-system`).
- verify: validate profile JSON, required docs, skill frontmatter, Markdown links, module `AGENTS.md` landmarks, generated module layouts, the strict application dependency policy, the dependency-injection wiring policy, and generated BOM coordinates/constraints.

The scaffold records the selected backend, `module_layout: top-level-core-feature`, `auth_flow: oauth2-authorization-code-pkce`, `app_stack: weft-standard`, `navigation: nav3-koin-getall`, `dependency_policy: required-stack-and-strict-allowlist`, `gradle_structure: multi-project-with-build-logic`, and `ios_implementation: kotlin-first` in WEFT.md. A client-only scaffold records `backend: none` and contains no server or Supabase module. Every profile requires Ktor Client, Ktorfit, Kotlin Serialization, Koin Annotations, exactly one Weft design system, Navigation 3 through `weft-navigation`, a multi-project layout, and an included `build-logic` build. Every Gradle project applies a `weft.*` convention plugin. The supported backend paths are Spring Boot, Supabase, and client-only; client-only means no Weft-operated backend is generated. PKCE is a Weft native sign-in policy and does not inherently require an application backend. When Gradle build files are present, project verification checks the required module ownership, convention build, stack coordinates, direct dependency coordinates, `add`/`addProvider` declarations, and aliases from the default version catalog against `harness/dependency-policy.json`. It enforces the top-level `core/<capability>` and `feature/<capability>` namespaces and rejects a `shared/` wrapper directory. The app installs exactly one design system — `:weft-designsystem:montage` (the default when the choice is unspecified), `:weft-designsystem:material3`, or `:weft-designsystem:miuix` — and WEFT.md records it as `design_system: <id>`; the scaffold CLI takes `--design-system`. App and feature modules never depend on or import an underlying library (montage-kmp, Compose Material/Material3, MIUIX) directly: screens use the `Weft*` components and `WeftTheme` tokens from `:weft-core`, a module declaring Compose UI foundations must also declare its one design system, and a module declaring two leaves or importing an underlying library fails with `file:line`. Both `verifyWeftDependencies` and `python3 scripts/weft.py verify` enforce these rules, and `verifyWeftPlugins` rejects a second design-system installation in source. Skills are also checked for backend-choice, PKCE, the required stack, the single design system, screen UI and window-inset rules (`weft-ui`), and Kotlin-first Apple-platform rules. The scaffold writes `settings.gradle.kts`, `gradle/libs.versions.toml`, `build-logic` conventions, per-module `build.gradle.kts` files, the selected app shells and entry points, the Gradle wrapper, and a starter CI workflow, but it still does not pin a validated toolchain tuple, generate an Xcode project, or prove a build — plugin versions for KSP, Ktorfit, and Koin still come from the tuple recorded in WEFT.md. Do not describe its output as a buildable app.

## Target selection

Both `plan` and `scaffold` accept `--targets` with a comma- or space-separated list (repeatable) from the canonical vocabulary `android`, `ios`, `desktop`, `wasm` (aliases `jvm` for `desktop`, `web` for `wasm`). Every profile defaults to `android, ios` when `--targets` is omitted, and `WEFT.md` records the resolved selection as `targets: <ids>` alongside a `## Targets` summary.

| Target | Source set | App shell | Entry points | HTTP engine (`core/network`) |
| --- | --- | --- | --- | --- |
| `android` (Android) | `androidMain` | `androidApp/` | `androidApp/src/main/AndroidManifest.xml`, `MainActivity.kt` (`setContent`) | `io.ktor:ktor-client-okhttp` |
| `ios` (iOS) | `iosMain` | `iosApp/` | `iosApp/iosApp/iOSApp.swift` (`ComposeUIViewController`), `ContentView.swift` | `io.ktor:ktor-client-darwin` |
| `desktop` (Desktop JVM) | `jvmMain` | `desktopApp/` | `desktopApp/build.gradle.kts` (`mainClass`), `Main.kt` (`fun main(`) | `io.ktor:ktor-client-cio` |
| `wasm` (Web Wasm) | `wasmJsMain` | `webApp/` | `webApp/src/wasmJsMain/resources/index.html`, `Main.kt` (`ComposeViewport`) | `io.ktor:ktor-client-js` |

Unselected platform shells and source sets are omitted. For Web Wasm, `weft.target-wasm` and `weft.wasm-app` declare `wasmJs()` without a `browser()` or `nodejs()` test environment, because enabling one makes the Kotlin plugin inject Node.js/Yarn project repositories and fail `RepositoriesMode.FAIL_ON_PROJECT_REPOS`.

A generated project also pins the Web target's Compose Resources. `gradle/libs.versions.toml` keeps `compose-components-resources` on the `compose` version (1.12 or newer) and the Web shell declares that alias, because a reader older than 1.12 copies fetched bytes with a `@JsFun` body that dereferences `wasmExports` — an identifier the Kotlin 2.5.0 Web glue no longer defines — so every resource read throws and the page stays blank. The scaffold writes `scripts/verify_compose_resources.py`, which `python3 scripts/weft.py verify --project <path>` also runs, and `verifyWeftDependencies` fails a declared Compose Resources version below `weft { minimumComposeResourcesVersion }` (1.12 by default) with both versions named. On Weft 0.9.1 or newer no hand-written `wasmExports` shim is needed in the Web `Main.kt`; an app that still carries one from 0.9.0 can delete it.

Both verification paths enforce target consistency:

- `python3 scripts/weft.py verify --project <path>` validates `targets:` in `WEFT.md`, rejects stale platform shells for unselected targets, requires every selected target's entry points, checks `weft.target-*` convention declarations on every KMP module, checks that the target convention files exist in `build-logic/src/main/kotlin/`, verifies that each app shell's `AGENTS.md` describes its target, and checks only the HTTP engines required by the selected targets.
- `:weft-gradle-plugin` registers `verifyWeftTargets` (wired into `check`, skipped when `weft { targets }` is empty). When a module declares `weft { targets.set(setOf(...)) }`, the task verifies valid target ids, `weft.target-*` / target declarations, platform source set directories, a `weft.*` convention plugin, KMP compile tasks, app shell entry points when `appTargets = true`, target mentions in `AGENTS.md`, and that platform HTTP engines are never placed in `commonMain`.

## Continuous integration

A scaffolded app starts with CI, so the architecture gates are enforced from the first push instead of after someone remembers to add a workflow. The generator writes `.github/workflows/verify.yml` and copies the Gradle wrapper the Weft checkout builds with.

The workflow runs on `ubuntu-latest` with Temurin 17 on `main` pushes, pull requests, and manual dispatch, holds `contents: read`, and cancels an unfinished pull-request run when a newer push supersedes it. It runs:

- `./gradlew verifyWeftPlugins verifyWeftDependencies verifyWeftAgents` — the three architecture gates, across every project that applies the plugin.
- one compile check for the cheapest selected target, in the order Desktop JVM (`:desktopApp:compileKotlin`), Web Wasm (`:webApp:compileKotlinWasmJs`), Android (`:androidApp:compileDebugKotlin`). It compiles one app shell and its module graph without assembling, linking, or running tests, so the check stays cheap on every push.

The Android SDK step is written only when Android is a selected target: it installs the platform `gradle.properties` declares (`android.compileSdk`, defaulting to the convention's `36`). Every Weft module carries the Android KMP library plugin, so the job sets up the SDK even for a Desktop or Web app.

Apple verification stays opt-in: Kotlin/Native Apple compilation and framework linking need a macOS runner, so the starter workflow has no macOS job, and an app that selects only `ios` starts with the gates and a comment that says why the compile step is missing. Add a `workflow_dispatch`-gated macOS compile job when the app pins its Apple toolchain tuple.

A structural scaffold still does not build: until the toolchain tuple is implemented, the workflow stops at
build-logic plugin resolution, and that red run is the accurate report of an unimplemented build rather than a
defect in the workflow.

`WEFT.md` records the contract as `ci_workflow: .github/workflows/verify.yml` and `ci_compile: <task>`. `python3 scripts/weft.py verify --project <path>` fails when a recorded workflow is missing or no longer runs one of the three gates, and a project that keeps its own CI drops the `ci_workflow:` line to opt out. Adding a target after scaffolding means updating the compile step, the Android SDK step, and `targets:` in `WEFT.md` in the same change.

## Module AGENTS.md landmarks

Every module keeps a hierarchical `AGENTS.md` landmark, and both `python3 scripts/weft.py verify` and
`:weft-gradle-plugin`'s `verifyWeftAgents` enforce it. The scaffold writes a project-root `AGENTS.md`
that maps the modules and one `AGENTS.md` inside every generated module directory, linked to the root
map. Each module document names the module in its `# ` title and covers its role, entry points and
public API, dependencies and hierarchy, module rules, and verification commands. Heading keywords
are matched, not exact headings, and a working relative link to the parent `AGENTS.md` satisfies the
hierarchy section, so a document can stay short. A missing document, a title that does not name the
module, fewer than 200 characters of description outside headings and code, a dead `AGENTS.md` link,
or a missing section fails the build with the module path and that reason. The rule exists to save
context: an agent reads one module's map instead of the whole repository. In this repository the
module directories come from `settings.gradle.kts`, so a new Gradle module needs its landmark in the
same change; a generated or vendored consumer module can disable the rule with
`weft { requireModuleAgents = false }`. `WEFT.md` records `module_agents: hierarchical-per-module`.

## Compose preview policy

Every concrete `@Composable` in scanned Weft sources is preview-required because the structural scanner cannot infer whether it renders UI. `verifyWeftPlugins` (offline, part of `check`) fails when a scanned concrete composable has no `@Preview @Composable` coverage, reporting the name and `file:line`; a scanned preview covers a target only through a unique unqualified direct call resolved by same-package visibility or a direct explicit import. The scanner recognizes `androidx.compose.runtime.Composable`, `androidx.compose.ui.tooling.preview.Preview`, and the legacy `org.jetbrains.compose.ui.tooling.preview.Preview`, including direct imports, import aliases, and source `typealias` chains to them; external typealiases are outside its guarantee. A non-previewable adapter uses `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` on that function only, with `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` on the directly preceding line. The skills require deterministic fake state and no network or production credentials in previews; the structural scanner does not verify these data/network properties.

## Dependency injection and Weft runtime wiring

The offline checks report the wiring patterns Weft does not accept: a hand-written Koin DSL graph, an app-owned `Weft { install(...) }` runtime factory, two definitions that share one unqualified binding, and a contribution that container aggregation never sees. Each finding reports only `file:line`; the report does not reproduce source. It includes the accepted pattern and the reason-marked file-level opt-outs.

Koin Annotations builds the graph, and capability contributions build the Weft runtime:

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

A `List<WeftContribution>` parameter is the aggregation the Koin Compiler Plugin turns into `getAll<WeftContribution>()`, so it is correct only when every contribution is bound under `WeftContribution`. Give each contribution its own concrete primary type and add the interface with `binds = [WeftContribution::class]`; never declare two `@Single` definitions that both return `WeftContribution` without a qualifier. Koin keys definitions by type and qualifier, so the second definition overwrites the first in `InstanceRegistry`, Koin's compile-time graph check stays silent, and the app fails at first use with `MissingWeftPluginException`. The same rule holds for `WeftNavEntry`. The fix for a shared binding is one of: a distinct concrete type plus `binds`, one merged `@Module(includes = [...])` graph, or `@Named("<slot>")` when the type really is a single slot.

`verifyWeftPlugins` also resolves `weft.get(XPlugin::class)` next to `weft.get<XPlugin>()`, and counts a capability artifact (`GpsWeftContribution`, `KakaoMapKoinModule`, and the rest of the published contributions and modules) as installing its plugin type. A required lookup with no install and no contribution in the scanned sources fails with `file:line`. Two design-system installations fail as well, whether they are second `install(...)` calls or two design-system contributions in one graph.

A runtime-only Weft factory may use `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`. A runtime-only Koin DSL module with no annotation equivalent may use `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>`. A deliberate shared binding may use `// WEFT_ALLOW_SHARED_BINDING: <reason>`, and a contribution intentionally outside aggregation may use `// WEFT_ALLOW_DETACHED_CONTRIBUTION: <reason>`. Each marker is file-level and requires a written reason. `verifyWeftPlugins` runs inside `check`, and `python3 scripts/weft.py verify` applies the same wiring checks to a generated project.

The static scan reads source structure, not the assembled object graph, so a referenced contribution counts as registered even when it never reaches `Weft(...)`. Every app also ships a startup smoke test that starts the real Koin application and resolves each installed plugin, which is the runtime guarantee; the scaffold template is in [startup-smoke-test.md](../skills/weft-scaffold/references/startup-smoke-test.md).

## App Builder plugin

The package at `plugins/weft-app-builder` has one shared `skills/weft-app-builder/SKILL.md` and a bundled required-stack reference. Codex discovers the package through `.agents/plugins/marketplace.json`, Claude Code through `.claude-plugin/marketplace.json`, and Gemini CLI through `gemini-extension.json` at the package root. The native manifests share a name and version with the portable manifest. Claude Code and Gemini CLI discover the default package-local `skills/` directory; neither needs a second copy of the skill.

Follow the [installation instructions](../README.md#install-the-weft-app-builder-plugin). With the Weft checkout available, the repository's current architecture docs remain authoritative. The installed skill can use the tools made available by its host session, but the package does not install external tools or include a second copy of the scaffold CLI.

Run `./scripts/verify.sh` after package changes. It checks manifest consistency, marketplace paths, and the shared skill files. For native smoke tests, validate the Claude Code manifest with `claude plugin validate ./plugins/weft-app-builder` and confirm Gemini CLI discovers the skill after installing the extension. See the [Claude Code manifest reference](https://code.claude.com/docs/en/plugins/manifest-reference) and [Gemini CLI extension reference](https://geminicli.com/docs/extensions/reference/).

## Profiles

- `kmp-core-supabase`: share Kotlin core behavior, keep app UI in Kotlin, and use Supabase Auth and managed backend services.
- `kmp-core-spring-service`: share Kotlin core behavior, keep app UI in Kotlin, and operate a separate Spring Boot service.
- `kmp-core-client-only`: share Kotlin core behavior, keep app UI in Kotlin, and use device-local state without a Weft-operated backend.
- `cmp-supabase`: share Android/iOS screens with CMP and use Supabase Auth and managed backend services.
- `cmp-spring-service`: share Android/iOS screens with CMP and operate a separate Spring Boot service.
- `cmp-client-only`: share Android/iOS screens with CMP and use device-local state without a Weft-operated backend.

Profiles are JSON manifests under harness/profiles. Each profile must provide a unique ID, intended use, module list, and responsibility for each module.

## Generated project record

The Weft Architect skill asks whether the team will operate a separate server: yes selects the matching Spring Boot profile; no selects the matching Supabase profile when the app still needs a backend, and the client-only profile when it needs none. Choose client-only when the app needs no backend: state remains on the device and any remote API belongs to an external service the team already depends on. WEFT.md records:

- Weft profile ID and generator version.
- UI-sharing and backend path. Client-only profiles record `backend: none`.
- The module layout as `module_layout: top-level-core-feature`.
- OAuth 2.0 Authorization Code with PKCE as the native sign-in flow.
- Generated modules and responsibilities.
- The unresolved toolchain tuple and next decisions.
- The strict application dependency policy that generated modules must follow.
- The required Ktor/Ktorfit, one Weft design system, Koin Annotations, and Navigation 3 stack and the profile modules that own each part.
- The included `build-logic` build and multi-project Gradle layout.
- The starter CI workflow, the compile check it runs, and the target set it covers.
- Kotlin-first iOS ownership and the narrow permitted Swift boundaries.

Update the manifest and module READMEs when changing a generated project, before treating the structure as a new template.

## Required library and convention placement

- `core/network` declares Ktor Client, its Android/iOS engines, Kotlin Serialization JSON, and Ktorfit.
- `composeApp` (CMP) or `feature/home` (KMP-core) declares one Weft design system, Koin Annotations/runtime, `weft-navigation`, and the Navigation 3 host dependencies.
- Client modules use the top-level `core/<capability>` and `feature/<capability>` namespaces, mapping to `:core:<capability>` and `:feature:<capability>` projects; no `shared/` wrapper directory is used.
- `build-logic` applies the Ktorfit/KSP and Koin Compiler Plugins through versioned `weft.*` convention plugins. App project modules apply those conventions; product library coordinates remain declared in their owning modules.
- `gradle/libs.versions.toml` is the single version catalog for libraries and plugins.

## Next harness milestones

1. Turn the standard multi-module profile into a buildable KMP-core template with the required libraries and convention plugins.
2. Add a CMP template on the same dependency and build-logic baseline.
3. Verify Android and iOS builds, Ktorfit code generation, Koin graph validation, and design-system rendering in CI.
4. Validate one SwiftPM-import fixture, including clean/incremental build and a native SDK flow.
5. Mark a scaffold stable only after its template and release workflow are reproducible.
