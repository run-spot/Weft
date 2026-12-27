# Application Dependency Policy

Every Weft app uses the same required quality baseline. The stack is a project convention, not a menu of optional libraries. Keep modules small and responsibilities explicit so the same architecture can scale from a sample app to a maintained product.

## Required app stack

- **HTTP:** `ktor-client-core`, target-scoped platform engines (`ktor-client-okhttp` in `androidMain` for Android, `ktor-client-darwin` in `iosMain` for iOS/Apple, `ktor-client-cio` in `jvmMain` for Desktop JVM, and `ktor-client-js` in `wasmJsMain` for Web Wasm — only the engines for the app's selected targets are required, and `commonMain` must never declare a platform engine), `ktor-serialization-kotlinx-json`, and `de.jensklingenberg.ktorfit:ktorfit-lib-light`. Define remote APIs with Ktorfit in `core/network`; keep transport, serialization, and engine selection in that module. Use one shared version catalog for library and plugin versions.
- **Dependency injection:** Koin Annotations is the only accepted graph (`@Module`, `@ComponentScan`, `@Configuration`, `@Single`, `@Factory`). Never use the Koin DSL (`module { single { ... } }`, `factory { ... }`, `singleOf`, `startKoin { modules(module { ... }) }`). Build the Weft runtime from capability contributions (`Weft(getAll<WeftContribution>())` or `@Single fun weft(contributions: List<WeftContribution>)`) instead of enumerating `install(...)` in app code. `verifyWeftPlugins` fails both patterns. Runtime-only configuration is the only documented exception and uses `WEFT_ALLOW_MANUAL_WEFT_INSTALL` or `WEFT_ALLOW_MANUAL_KOIN_DSL` with a written reason.
- **Design system:** exactly one Weft design system for Compose app UI — `run.thespot.weft:weft-designsystem-montage` (Montage KMP, the default when the choice is unspecified), `run.thespot.weft:weft-designsystem-material3` (Compose Material 3), or `run.thespot.weft:weft-designsystem-miuix` (MIUIX). An app and its feature modules never depend on or import the underlying library (`run.thespot.montage:montage-kmp`, Compose Material/Material3, MIUIX) directly; screens use the `Weft*` components and `WeftTheme` tokens from `:weft-core`.
- **Navigation:** Weft's standard Navigation 3 stack — `org.jetbrains.androidx.navigation3:navigation3-ui`, `androidx.navigation3:navigation3-runtime`, `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3`, `org.jetbrains.androidx.navigationevent:navigationevent-compose`, `androidx.savedstate:savedstate`, and `run.thespot.weft:weft-navigation` — with feature-owned `@Factory` entries collected by `koin.getAll<WeftNavEntry>()`. See [Navigation 3 and transition policy](navigation.md).
- **Gradle structure:** every app is a Gradle multi-project build with an included `build-logic` build and a shared version catalog at `gradle/libs.versions.toml`. Every Gradle project module applies a convention plugin from the `weft.*` namespace. Convention plugins own shared Kotlin, KMP, Compose, KSP, Koin Compiler Plugin, test, and Android configuration. Product dependencies stay declared in the module that uses them so Weft verification can inspect them.

The app client uses top-level `core/<capability>` and `feature/<capability>` namespaces, which map directly to `:core:<capability>` and `:feature:<capability>` Gradle projects. `core/network` owns the Ktor/Ktorfit clients and data adapters. CMP profiles place the composition root and the Weft UI in `composeApp`; KMP-core profiles place Kotlin UI and the composition root in `feature/home`. Backend implementation stays in the selected `server/` or `supabase/` boundary.

Client-only profiles generate no server or Supabase module. They keep state on the device and may call external services the team already depends on using public client identifiers. Provider secrets and privileged keys stay out of the app.

The versions of Ktorfit, KSP, Koin, the selected design system library (Montage, Compose Material 3, or MIUIX), Kotlin, Compose, Gradle, AGP, and Xcode must be selected together and validated for Android and iOS. Do not silently replace a required library when a tuple fails. Record the incompatibility as a blocker, choose a compatible tuple, and verify both platform builds before calling the scaffold build-ready.

## Design system rule

The design system is the interchangeable UI layer, and the same architecture as the map providers applies: `:weft-core` owns the provider-neutral contract, and each `:weft-designsystem:*` leaf implements it behind a plugin.

- **The contract:** `WeftDesignSystem` in `:weft-core` is both the capability installed through `Weft` and the renderer of the shared components. `WeftTheme` carries the semantic tokens (`WeftColors`, `WeftTypography`, `WeftSpacing`, `WeftShapes`), and `WeftText`, `WeftAnnotatedText`, `WeftButton`, `WeftTextField`, `WeftSwitch`, `WeftCard`, `WeftTopBar`, `WeftDivider`, `WeftSurface`, `WeftListItem`, `WeftChip`, `WeftSkeleton`, `WeftStateView`, `WeftBottomNavigation`, `WeftScaffold`, `WeftBottomSheet`, `WeftActionSheet`, `WeftDialog`, and `WeftSnackbar`/`WeftSnackbarHost` delegate to the installed implementation. `WeftActionSheet` and `WeftButtonVariant.Glass` arrived after the `0.6.0` release and ship from `0.7.0`, and `WeftSegmentedControl`, `WeftTopBarItem.menu` and `WeftNavItem.badge` ship from `0.8.0`, with `WeftSlider` and the data `WeftTopBar` subtitle from `0.9.0`, so a leaf built against an older contract does not implement them. `WeftPersistentSheet` is the exception in this core module: no leaf offers a non-modal sheet, so this one composable draws the leaf's `WeftSurface` with the theme's large shape and surface color instead of delegating, and it leaves back navigation to the screen. `WeftApp(weft)` applies the design system's theme once the runtime has one installed; `WeftThemeProvider` applies an explicit light or dark mode. `WeftScaffold` defaults `contentWindowInsets` to `WindowInsets.safeDrawing`, so the Android status bar, display cutout, gesture bar, and iOS safe area stay clear when the screen applies its `innerPadding`; its `snackbarHost` slot places the feedback bar above the bottom bar with `navigationBarsPadding()` and `imePadding()`. The Android activity calls `enableEdgeToEdge()` before `setContent`, and keyboard or bottom-bar cases use `imePadding()` and `navigationBarsPadding()`.
- **The leaves:** `:weft-designsystem:montage` (Montage KMP, the default), `:weft-designsystem:material3` (Compose Material 3), and `:weft-designsystem:miuix` (MIUIX). Each publishes as `run.thespot.weft:weft-designsystem-<id>` and is version-aligned by `:weft-bom`. Only a leaf may depend on its underlying library, and it keeps that dependency in `implementation` scope so an app never compiles against it. The leaf also sets the app's Android floor: Montage declares `minSdk` 26, while Material 3 and MIUIX run at the Weft convention floor of 24.
- **Exactly one:** an app declares one leaf and installs its plugin once. Every leaf declares `type = WeftDesignSystem::class`, so a second installation fails with `DuplicateWeftPluginException`; `verifyWeftDependencies` fails a module that declares two leaves, and `verifyWeftPlugins` fails source that installs two. When the choice is unspecified or the user says it does not matter, use Montage (`:weft-designsystem:montage`).
- **No direct use:** an app or feature module must not declare or import `run.thespot.montage:montage-kmp`, Compose Material/Material3, or MIUIX. That is a policy violation that `verifyWeftDependencies` and `python3 scripts/weft.py verify` report with the file and line. Compose runtime, UI, foundation, and (when needed) `components-resources` are approved foundations, and a module that declares them also declares its one design system; `weft { requireDesignSystemForComposeUi = true }` is the default. A declared `components-resources` must be 1.12 or newer: the reader bundled with Compose 1.10 copies fetched bytes with a `@JsFun` body that dereferences `wasmExports`, which the Kotlin 2.5.0 Web glue no longer defines, so it throws on the first resource read and leaves a blank Web page. `verifyWeftDependencies` fails a lower declaration with both versions named, and `weft { minimumComposeResourcesVersion }` raises or turns off that floor.
- **Adding a primitive:** add it to `:weft-core` and every `:weft-designsystem:*` leaf together, through a policy change. Do not work around a missing primitive in the app. A genuine exception can approve only one coordinate with `weft { allowedDependencies.add("group:name") }`.

The `grr-drive-log` app previously diverged by declaring Compose Material 3 directly; that is the exact failure this rule prevents.

## Navigation rule

Navigation 3 is the only navigation library a Weft app uses. Features own their `@Serializable` `NavKey` routes and one `WeftNavEntry` implementation annotated with Koin `@Factory(binds = [WeftNavEntry::class])`; the presentation module collects every entry with `koin.getAll<WeftNavEntry>()` and renders `WeftNavHost` from `run.thespot.weft:weft-navigation`. The host derives the polymorphic `NavKey` serializers module from the collected entries, so a feature module never edits the host. `WeftNavTransitions` is the default push/pop/predictive-pop transition set; overrides require a recorded decision. Do not add Compose Navigation, Voyager, Decompose, or an app-owned back-stack library beside it. See [Navigation 3 and transition policy](navigation.md).

## Other approved direct dependencies

Application modules may also directly depend on:

- Weft artifacts in `run.thespot.weft` whose artifact IDs start with `weft-`.
- Kotlin, coroutines, serialization runtime, Compose runtime/UI/foundation (including `org.jetbrains.compose.runtime`, `org.jetbrains.compose.ui`, `org.jetbrains.compose.foundation`, and required `components-resources`), plus approved AndroidX Activity, Credentials, Lifecycle, SavedState, and Core foundations. Material and Material3 groups are excluded.
- Koin artifacts needed by the required annotated app graph.

These foundations are listed in [the machine-readable dependency policy](../../harness/dependency-policy.json). Kotlin/Gradle plugins, Android SDKs, and Apple SDKs are toolchain or platform APIs, not application libraries.

Do not add another direct library for dependency injection, storage, image loading, analytics, logging, date/time, or UI components. Navigation is the Weft Navigation 3 stack and its `:weft-navigation` host, not a second navigation library: Compose Navigation, Voyager, Decompose, and app-owned back-stack libraries are not approved. Use platform APIs or add the missing capability to Weft or Montage through an explicit policy and template change. Do not install a one-off dependency in an app or convention plugin to bypass the allowlist.

The allowlist applies to direct dependencies. Approved libraries may have transitive dependencies required to implement their APIs; do not redeclare those transitive components directly unless they are also allowlisted.

## iOS implementation policy

- Keep app startup and `UIApplicationDelegate`-level product behavior in Kotlin. Any Swift app shell needed by Xcode only boots or forwards into Kotlin.
- Implement app screens, state, and business behavior in Kotlin. Do not add SwiftUI app screens.
- Swift app code is permitted for Xcode widgets and extensions, or for the narrow compatibility façade described below.
- Keep `Package.swift` dependencies out of app targets. SDK packages belong behind an approved Weft KMP bridge.

### Swift-only SDK bridge

If a required SDK exposes only Swift APIs that Kotlin/Native cannot import through SwiftPM, create the smallest Swift package façade with an Objective-C-visible API. Keep the façade limited to bridging that SDK; do not put app behavior in it. Declare the package through the KMP module's SwiftPM import configuration and call the Objective-C-compatible API from `iosMain`. Publish the Kotlin bridge library as the corresponding `run.thespot.weft:weft-*` artifact.

Maven Central distributes the Kotlin bridge artifact; it does not embed the Swift package source. Commit the SwiftPM dependency declaration and resolved version lock with the bridge source. Gradle/KMP consumers rely on Kotlin Gradle Plugin support for transitive SwiftPM dependencies, which must be verified with the selected plugin version. Native SwiftPM consumers need a separately published XCFramework package. Verify the complete iOS link and archive path before release.

## Verification

`python3 scripts/weft.py verify --project <path>` checks the required stack, Gradle multi-project structure, included convention build, direct Maven dependencies, and the top-level module namespaces when Gradle build files are present. It rejects client modules outside `core/<capability>` and `feature/<capability>` and rejects a `shared/` wrapper directory. The verifier supports direct coordinates, `add`/`addProvider` configuration declarations, and aliases from the default `gradle/libs.versions.toml` catalog. Unsupported or unresolved dependency notation fails closed and requires conversion to a checked form before approval. Declare product libraries in the module that uses them; convention plugins standardize build configuration, not hide app dependencies.

Every app chooses Spring Boot, Supabase, or client-only. A separately operated Spring Boot server is present only in Spring-backed profiles. Supabase-backed profiles include their Supabase project boundary but do not add a JVM server module. Client-only profiles have no Weft-operated backend. Server-only dependencies are outside the app allowlist and must follow the selected backend architecture.

Weft app convention plugins apply `:weft-gradle-plugin` (`id("run.thespot.weft.verify")`) and set `weft { enforceDependencyWhitelist = true }` by default. Generic consumers of the Gradle plugin opt in explicitly. `verifyWeftDependencies` runs with `check`, rejects direct underlying design-system libraries, fails a module that declares more than one design system, and requires one design system when Compose UI-layer dependencies are declared. Other dependencies fail when neither `allowedDependencyGroups` nor `allowedDependencies` approves them. Exact `allowedDependencies` entries are the explicit exception path. The task inspects declared external modules and project dependencies; file dependencies are skipped, test source sets are outside the allowlist, and an approved library may bring any transitive dependency its API needs. The machine-readable list in [`harness/dependency-policy.json`](../../harness/dependency-policy.json) remains the source of truth; the Gradle defaults mirror its design-system leaves and platform groups.

## References

- [Ktor Multiplatform client](https://ktor.io/docs/client-create-multiplatform-application.html)
- [Ktorfit installation and KMP setup](https://foso.github.io/Ktorfit/installation/)
- [Koin Compiler Plugin](https://insert-koin.io/docs/intro/koin-compiler-plugin/)
- [Montage KMP design system](https://github.com/run-spot/montage-kmp)
- [Compose Multiplatform Material 3](https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-material3.html)
- [MIUIX for Compose Multiplatform](https://github.com/compose-miuix-ui/miuix)
- [Gradle Java Platform and Maven BOMs](https://docs.gradle.org/current/userguide/java_platform_plugin.html)
- [Kotlin SwiftPM import into KMP](https://kotlinlang.org/docs/multiplatform/multiplatform-spm-import.html)

Measured on 2026-12-02 on macOS x86_64 with AGP 9.3.1 and Gradle 9.7.0: Kotlin 2.4.21 / Compose Multiplatform 1.12.1 compiled Montage 0.0.12 `DesignSystemTheme` and `WantedButton` when Compose runtime/UI 1.12.1 were explicitly declared. The 0.0.12 module metadata declares Compose dependencies with `implementation` scope only. The design-system adapters pin one underlying library each (`montage-kmp:0.0.12`, `org.jetbrains.compose.material3:material3:1.9.0`, `top.yukonga.miuix.kmp:miuix-ui:0.9.4`) and the Weft `verify` build compiles all three for Android and iOS; that CI result is the support claim. This measurement alone is not one.

Reviewed 2026-12-02.

### Image loading and standalone builds

The default policy approves `io.coil-kt.coil3:coil-core` for image loading. It does not approve Coil UI libraries.
The CLI excludes standalone nested Gradle builds with their own settings from app dependency and UI import checks.
Register app modules and included builds explicitly in `settings.gradle.kts` so they remain in scope.
