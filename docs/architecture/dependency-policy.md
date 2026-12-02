# Application Dependency Policy

Every Weft app uses the same required quality baseline. The stack is a project convention, not a menu of optional libraries. Keep modules small and responsibilities explicit so the same architecture can scale from a sample app to a maintained product.

## Required app stack

- **HTTP:** `ktor-client-core`, `ktor-client-okhttp` for Android, `ktor-client-darwin` for Apple targets, `ktor-serialization-kotlinx-json`, and `de.jensklingenberg.ktorfit:ktorfit-lib-light`. Define remote APIs with Ktorfit in `core/network`; keep transport, serialization, and engine selection in that module. Use one shared version catalog for library and plugin versions.
- **Dependency injection:** Koin Annotations is the only accepted graph (`@Module`, `@ComponentScan`, `@Configuration`, `@Single`, `@Factory`). Never use the Koin DSL (`module { single { ... } }`, `factory { ... }`, `singleOf`, `startKoin { modules(module { ... }) }`). Build the Weft runtime from capability contributions (`Weft(getAll<WeftContribution>())` or `@Single fun weft(contributions: List<WeftContribution>)`) instead of enumerating `install(...)` in app code. `verifyWeftPlugins` fails both patterns. Runtime-only configuration is the only documented exception and uses `WEFT_ALLOW_MANUAL_WEFT_INSTALL` or `WEFT_ALLOW_MANUAL_KOIN_DSL` with a written reason.
- **Design system:** `run.thespot.montage:montage-kmp` for Compose app UI. Montage KMP is the only Compose UI/design-system library an app module may declare. Declaring Compose Material (`androidx.compose.material*`, `org.jetbrains.compose.material*`) directly is a policy violation.
- **Navigation:** Weft's standard Navigation 3 stack — `org.jetbrains.androidx.navigation3:navigation3-ui`, `androidx.navigation3:navigation3-runtime`, `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3`, `org.jetbrains.androidx.navigationevent:navigationevent-compose`, `androidx.savedstate:savedstate`, and `run.thespot.weft:weft-navigation` — with feature-owned `@Factory` entries collected by `koin.getAll<WeftNavEntry>()`. See [Navigation 3 and transition policy](navigation.md).
- **Gradle structure:** every app is a Gradle multi-project build with an included `build-logic` build and a shared version catalog at `gradle/libs.versions.toml`. Every Gradle project module applies a convention plugin from the `weft.*` namespace. Convention plugins own shared Kotlin, KMP, Compose, KSP, Koin Compiler Plugin, test, and Android configuration. Product dependencies stay declared in the module that uses them so Weft verification can inspect them.

The app client uses top-level `core/<capability>` and `feature/<capability>` namespaces, which map directly to `:core:<capability>` and `:feature:<capability>` Gradle projects. `core/network` owns the Ktor/Ktorfit clients and data adapters. CMP profiles place the composition root and Montage UI in `composeApp`; KMP-core profiles place Kotlin UI and the composition root in `feature/home`. Backend implementation stays in the selected `server/` or `supabase/` boundary.

Client-only profiles generate no server or Supabase module. They keep state on the device and may call external services the team already depends on using public client identifiers. Provider secrets and privileged keys stay out of the app.

The versions of Ktorfit, KSP, Koin, Montage, Kotlin, Compose, Gradle, AGP, and Xcode must be selected together and validated for Android and iOS. Do not silently replace a required library when a tuple fails. Record the incompatibility as a blocker, choose a compatible tuple, and verify both platform builds before calling the scaffold build-ready.

## Compose UI and design system rule

Montage KMP (`run.thespot.montage:montage-kmp`) is the only Compose UI/design-system library an app or feature module may declare directly. Declaring Compose Material (`androidx.compose.material*`, `org.jetbrains.compose.material*`) directly is a policy violation. Compose runtime, UI, foundation, and (when needed) `components-resources` are approved foundations. The measured `montage-kmp:0.0.12` metadata exposes Compose runtime, UI, foundation, and Material3 dependencies with `implementation` scope only; those Compose APIs are not exposed on a consumer compile classpath. A module that directly declares Compose UI foundations must also declare Montage in that same module; `weft { requireMontageForComposeUi = true }` is the default.

Direct declarations from `androidx.compose.material`, `androidx.compose.material3`, `org.jetbrains.compose.material`, and `org.jetbrains.compose.material3`, including their subgroups and material-icons, are forbidden because they create a second design system beside Montage and split tokens and themes. The `grr-drive-log` app previously diverged by directly declaring Material3. If a component is missing, do not work around Montage in the app; add it to Montage or Weft through a policy change. A genuine exception can approve only one coordinate with `weft { allowedDependencies.add("group:name") }`.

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

Weft app convention plugins apply `:weft-gradle-plugin` (`id("run.thespot.weft.verify")`) and set `weft { enforceDependencyWhitelist = true }` by default. Generic consumers of the Gradle plugin opt in explicitly. `verifyWeftDependencies` runs with `check`, rejects direct Compose Material groups, and requires Montage when Compose UI-layer dependencies are declared. Other dependencies fail when neither `allowedDependencyGroups` nor `allowedDependencies` approves them. Exact `allowedDependencies` entries are the explicit exception path. The task inspects declared external modules only — project and file dependencies are skipped, test source sets are outside the allowlist, and an approved library may bring any transitive dependency its API needs. The machine-readable list in [`harness/dependency-policy.json`](../../harness/dependency-policy.json) remains the source of truth; the Gradle defaults mirror its platform groups.

## References

- [Ktor Multiplatform client](https://ktor.io/docs/client-create-multiplatform-application.html)
- [Ktorfit installation and KMP setup](https://foso.github.io/Ktorfit/installation/)
- [Koin Compiler Plugin](https://insert-koin.io/docs/intro/koin-compiler-plugin/)
- [Montage KMP design system](https://github.com/run-spot/montage-kmp)
- [Gradle Java Platform and Maven BOMs](https://docs.gradle.org/current/userguide/java_platform_plugin.html)
- [Kotlin SwiftPM import into KMP](https://kotlinlang.org/docs/multiplatform/multiplatform-spm-import.html)

Measured on 2026-12-02 on macOS x86_64 with AGP 9.3.1 and Gradle 9.7.0: Kotlin 2.4.21 / Compose Multiplatform 1.12.1 compiled Montage 0.0.12 `DesignSystemTheme` and `WantedButton` when Compose runtime/UI 1.12.1 were explicitly declared. The 0.0.12 module metadata declares Compose dependencies with `implementation` scope only. iOS target consumption and the Kotlin 2.2.20 / Compose 1.10.0 tuple remain unverified. This measurement is not a supported-version claim; version support still requires Weft CI.

Reviewed 2026-12-02.
