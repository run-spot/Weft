# Weft Required App Stack

Every Weft app profile uses the same libraries and build boundaries. Versions remain a separately verified toolchain decision.

## Libraries

| Responsibility | Required baseline |
| --- | --- |
| HTTP | `io.ktor:ktor-client-core`, `io.ktor:ktor-client-okhttp` for Android, `io.ktor:ktor-client-darwin` for Apple targets, and `io.ktor:ktor-serialization-kotlinx-json` |
| Typed API generation | `de.jensklingenberg.ktorfit:ktorfit-lib-light`, the Ktorfit Gradle plugin, and KSP |
| App dependency injection | `io.insert-koin:koin-core`, `io.insert-koin:koin-annotations`, and `io.insert-koin.compiler.plugin` |
| Compose design system | exactly one of `run.thespot.weft:weft-designsystem-montage` (default), `run.thespot.weft:weft-designsystem-material3`, or `run.thespot.weft:weft-designsystem-miuix` |
| Navigation | `run.thespot.weft:weft-navigation`, `org.jetbrains.androidx.navigation3:navigation3-ui`, `androidx.navigation3:navigation3-runtime`, and `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3` |

Do not use the deprecated Koin KSP processor. Ktorfit uses KSP; Koin uses its Compiler Plugin. Check their compatibility independently when selecting versions.

## Module ownership

- Every app profile puts the network layer in top-level `core/network`, under the `core/<capability>` namespace.
- CMP profiles put the UI plus Koin composition root in `composeApp`; their feature modules use the top-level `feature/<capability>` namespace.
- KMP-core profiles put Kotlin UI plus the composition root in `feature/home`, under the top-level `feature/<capability>` namespace.
- Client modules map directly to `:core:<capability>` and `:feature:<capability>` projects. Do not add a `shared/` wrapper directory.
- Declare each product dependency in the module that uses it. Convention plugins standardize build configuration and must not hide app dependencies from Weft verification.
- Every Gradle project module applies a `weft.*` convention plugin. The included `build-logic` owns Ktorfit/KSP, Koin Compiler Plugin, Kotlin/KMP, Compose, test, and Android conventions.
- Every feature module declares its `@Serializable` `NavKey` routes and one `@Factory(binds = [WeftNavEntry::class])` `WeftNavEntry`; the presentation module collects every entry with `koin.getAll<WeftNavEntry>()` and renders `WeftNavHost`. Adding a feature never edits the navigation host.
- Every module keeps a hierarchical AGENTS.md landmark: the project root `AGENTS.md` maps the modules, and each module directory keeps a short `AGENTS.md` that names the module and states its role, entry points and public API, dependencies and hierarchy, module rules, and verification commands. A module landmark links to the root map, so an agent reads only the module it is changing. `verifyWeftAgents` fails a build whose module document is missing, misnamed, or a placeholder.
- Keep Weft capability registration in `:weft-core`'s `WeftConfig`. App Koin definitions aggregate capability `WeftContribution` values; the core library stays Koin-free.


## Dependency injection and the Weft runtime

Koin Annotations is the only accepted app graph. Use `@Module`, `@ComponentScan`, and `@Configuration` on module classes, `@Single` or `@Factory` on definitions, and constructor injection for dependencies. The Koin Compiler Plugin assembles the graph.

Build the Weft runtime from capability contributions:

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

Use `Weft(getAll<WeftContribution>())` in a Koin definition or the `@Single` definition above. Capability modules own plugin registration and read credentials from Koin properties. Do not use `module { single { ... } }`, `factory { ... }`, `singleOf(...)`, `factoryOf(...)`, `scoped(...)`, or `startKoin { modules(module { ... }) }`. Do not enumerate plugins in app code with `Weft { install(...) }`.

Each contribution keeps a distinct concrete type and adds the interface with `binds = [WeftContribution::class]`; two unqualified `WeftContribution` definitions collapse into one in Koin's registry and the app fails at first use with `MissingWeftPluginException`. A contribution registered only under its own type is invisible to `getAll<WeftContribution>()`. `verifyWeftPlugins` reports both, resolves `weft.get(XPlugin::class)` against the installed plugins and published contributions, and fails a second design-system installation.

Every app keeps a startup smoke test that starts the real Koin application, resolves `Weft`, and resolves every installed plugin type and `WeftNavEntry`; the source scan cannot prove that a contribution reached `Weft(...)`.

A configuration that genuinely exists only at runtime may keep one `Weft { install(...) }` factory with `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`. A runtime-only DSL module with no annotation equivalent may use `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>`. Both markers are file-level, need a written reason, and are accepted by `verifyWeftPlugins`.

## Project boundary

Each profile is a Gradle multi-project build with a root version catalog at `gradle/libs.versions.toml` and an included `build-logic` build. Preserve the distinct Android and iOS entry points required by the selected profile. Apply the strict direct-dependency allowlist and reject dependencies outside its approved coordinates.

Every Weft app profile selects Spring Boot, Supabase, or client-only and uses OAuth 2.0 Authorization Code with PKCE for native sign-in. A self-operated server selects Spring Boot; use Supabase when the app needs a backend without a separately operated server. Client-only uses device-local state, generates no server or Supabase module, and may use an external PKCE-capable OIDC issuer when the app signs users in. All three paths use the same required libraries and allowlist. Keep provider secrets and privileged keys out of client code.

## Navigation 3

Navigation 3 is the only navigation library an app may use. Features own their routes and entries; the app host aggregates them with `getAll<WeftNavEntry>()` and the route serializers module is derived from the same contributions. Keep the `WeftNavTransitions` push, pop, and predictive defaults: a 5% horizontal slide with a fade, `EnterTransition.None togetherWith ExitTransition.None` for equal scenes, `defaultPredictivePopTransitionSpec()` on Apple platforms, and the swipe-edge-aware spec on Android. Do not add Compose Navigation, Voyager, Decompose, or an app-owned back stack.

## Compose design system

Every app installs exactly one Weft design system, chosen from `run.thespot.weft:weft-designsystem-montage` (Montage KMP, the default when the choice is unspecified), `run.thespot.weft:weft-designsystem-material3` (Compose Material 3), and `run.thespot.weft:weft-designsystem-miuix` (MIUIX). Declare one leaf in the presentation module and install its plugin once; two leaves or a second `install(...)` fail `verifyWeftDependencies` and `verifyWeftPlugins`, and the runtime rejects the second installation with `DuplicateWeftPluginException`.

App and feature modules must not depend on or import the underlying libraries (`run.thespot.montage:montage-kmp`, Compose Material/Material3, MIUIX); that is a policy violation. Screens use the `WeftTheme` tokens and the `WeftText` (with `WeftTextRole.Amount` for figures), `WeftAnnotatedText`, `WeftButton` (including `WeftButtonVariant.Glass`), `WeftTextField`, `WeftSwitch`, `WeftCard`, `WeftTopBar` (and its `WeftTopBarItem`/`WeftMenuItem` data form), `WeftDivider`, `WeftSurface`, `WeftListItem`, `WeftChip`, `WeftSegmentedControl`, `WeftSlider` (arrives with `0.9.0`), `WeftSkeleton`, `WeftStateView`, `WeftBottomNavigation`, `WeftScaffold`, `WeftBottomSheet`, `WeftActionSheet`, `WeftDialog`, `WeftAlertDialog`/`WeftConfirmDialog`, and `WeftSnackbarHost` components from `:weft-core`, which delegate to the installed design system (`WeftPersistentSheet` is drawn by `:weft-core` itself because no leaf offers a non-modal sheet). Compose runtime/UI/foundation are approved foundations, but a module declaring them must also declare its one design system (`weft { requireDesignSystemForComposeUi = true }`, the default). If a component is missing, add it to `:weft-core` and every `:weft-designsystem:*` leaf through a policy change. A genuine coordinate-specific exception uses `weft { allowedDependencies.add("group:name") }`.

## Compose previews

Preview every UI composable. Because the offline source scanner cannot infer whether a composable renders UI, every concrete `@Composable` in scanned sources ships with a `@Preview @Composable` function that calls it directly; `verifyWeftPlugins` fails the build when that coverage is missing. Parameterized screens and components use a `*Preview` wrapper with fake state and fake Weft capabilities, never network calls or production credentials. The scanner verifies structure only and does not prove data is fake or previews are network-free; check those requirements during authoring and review.

Use the canonical annotation identities `androidx.compose.runtime.Composable` and either `androidx.compose.ui.tooling.preview.Preview` or `org.jetbrains.compose.ui.tooling.preview.Preview`. Direct imports, direct import aliases, and source `typealias` chains that resolve to those identities are recognized; external typealiases are outside the scanner's guarantee, so write the canonical import. A non-previewable platform adapter or SDK bridge uses `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` on that function only, with `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` directly on the preceding line.
