---
name: weft-architect
description: "Choose a KMP/CMP project shape, backend path, module architecture, and dependency-injection wiring. Use whenever you create, migrate, extend, or wire a Weft app: choosing a profile, adding a module or feature, or writing app startup, DI registration, or Weft runtime construction. Do not use for a styling-only change inside one existing screen."
---

# Weft Architect

Turn product constraints into a reviewable KMP/CMP architecture decision. Start with target platforms, existing apps, UI-sharing goals, native SDK requirements, and backend ownership. If a Weft checkout is available, consult docs/architecture/project-shapes.md, module-layout.md, backend.md, apple-interop.md, dependency-policy.md, and toolchain-policy.md for the full rationale.

## Choose the backend path

A backend path is required: Spring Boot, Supabase, or client-only. Ask the user: “Will the team operate a separate server?” If the team will operate a separate server, choose Spring Boot. If no separate server will be operated and the app needs a backend, choose Supabase. Choose client-only only when the app needs no backend at all; `backend: none` means that no Weft-operated backend is generated. In a client-only app, state stays on the device and any remote API belongs to an external service the team already depends on. Record which service owns identity, token issuance, application APIs, data, secrets, and operations.

Use OAuth 2.0 Authorization Code with PKCE for native app sign-in. PKCE itself does not require an application backend; the backend path is a separate architecture decision. For Spring Boot, identify the PKCE-capable authorization issuer and distinguish authorization-code exchange from the API's resource-server token validation. For Supabase, use Supabase Auth and record its project, callback URLs, RLS policies, Edge Functions, and secret provisioning. For client-only, record any external issuer and API dependencies.

## Choose the UI-sharing shape

Choose the UI shape independently, then select the profile matching its backend path:

- `kmp-core-supabase`: share Kotlin domain/data behavior, keep platform UI in Kotlin, use Supabase; `feature/home` is the presentation module and composition root.
- `kmp-core-spring-service`: share Kotlin domain/data behavior, keep platform UI in Kotlin, operate a Spring Boot service; `feature/home` is the presentation module and composition root.
- `kmp-core-client-only`: share Kotlin domain/data behavior, keep platform UI in Kotlin, use device-local state without a generated backend; `feature/home` is the presentation module and composition root.
- `cmp-supabase`: share most Android/iOS UI with CMP and use Supabase; `composeApp` is the presentation module and composition root.
- `cmp-spring-service`: share most Android/iOS UI with CMP and operate a Spring Boot service; `composeApp` is the presentation module and composition root.
- `cmp-client-only`: share most Android/iOS UI with CMP and use device-local state without a generated backend; `composeApp` is the presentation module and composition root.

App screens and lifecycle behavior stay in Kotlin in every profile.

## Choose the design system

Every app installs exactly one Weft design system. Ask which visual language the product uses and offer the three leaves:

- `:weft-designsystem:montage` (`run.thespot.weft:weft-designsystem-montage`): Montage KMP; when the user says it does not matter or leaves the choice unspecified, the design system defaults to Montage.
- `:weft-designsystem:material3` (`run.thespot.weft:weft-designsystem-material3`): Compose Material 3 for teams that want the platform Material look.
- `:weft-designsystem:miuix` (`run.thespot.weft:weft-designsystem-miuix`): MIUIX for teams that want the MIUI visual language.

Exactly one design system is allowed: declare one of those leaves in the presentation module and install its plugin once. Two leaves, or a second `install(...)`, fail `verifyWeftDependencies` and `verifyWeftPlugins`, and the runtime rejects the second installation with `DuplicateWeftPluginException`. Screens are written against the `Weft*` components and `WeftTheme` tokens from `:weft-core`, so switching the leaf later is a build change rather than a screen rewrite. Screen UI, including the edge-to-edge window inset rules (`enableEdgeToEdge()` in the Android activity, `WeftScaffold` with its default `contentWindowInsets = WindowInsets.safeDrawing`, `innerPadding`, `imePadding`, and `navigationBarsPadding`), is covered by the `weft-ui` skill.

## Apply the required app baseline

Apply the dependency policy as a required stack plus hard allowlist. Every app uses Ktor Client, Kotlin Serialization JSON, and Ktorfit in `core/network`; Koin Annotations and the Koin Compiler Plugin at the composition root; Navigation 3 through `run.thespot.weft:weft-navigation` for app navigation; a Gradle multi-project build; and an included `build-logic` build with `weft.*` convention plugins. Every app also installs exactly one Weft design system: `:weft-designsystem:montage` (the default), `:weft-designsystem:material3`, or `:weft-designsystem:miuix`. App and feature modules never depend on or import the underlying libraries (`run.thespot.montage:montage-kmp`, Compose Material/Material3, MIUIX) directly; that is a policy violation and `verifyWeftDependencies` fails with the file. Keep `requireDesignSystemForComposeUi` enabled (the default) so a module using Compose UI foundations also declares its one design system; when a component is missing, add it to `:weft-core` and every `:weft-designsystem:*` leaf through a policy change rather than working around it in the app. Preview every UI composable: every concrete `@Composable` in scanned sources ships with a `@Preview @Composable` wrapper that supplies deterministic sample state, and `verifyWeftPlugins` fails the build when that coverage is missing. A composable that cannot render in a preview uses a function-level `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` with an adjacent reason comment. The scanner does not prove sample data is fake or preview code is offline; review those requirements separately. Use the profile's standard module mapping and never present these choices as optional. App modules may also directly use approved Weft artifacts and listed Kotlin/Compose/platform foundations. Do not recommend an unlisted library as a convenience or waive the policy for a project. In particular, do not add the Supabase Kotlin SDK directly to an app module; use the Weft login abstraction and approved networking. If a capability is missing, record a policy blocker and propose adding it to Weft through an explicit policy change.

Navigation 3 is the only navigation policy. Choose the Weft Navigation 3 pattern: each feature module declares its `@Serializable` `NavKey` routes and one `WeftNavEntry` annotated with Koin `@Factory`, the presentation module collects them with `koin.getAll<WeftNavEntry>()`, and the app renders `WeftNavHost`. The default `WeftNavTransitions` push, pop, and predictive transition set stays in place unless a design decision records an override. Never add Compose Navigation, Voyager, Decompose, or an app-owned back-stack library.

## Wire dependency injection and the Weft runtime

Use this app composition root:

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

Koin Annotations is the only accepted dependency injection graph: annotate the module class with `@Module`, `@ComponentScan`, and `@Configuration`; annotate definitions with `@Single` or `@Factory`; use constructor injection for dependencies.

A hand-written Koin DSL module is a policy violation. Never use `module { single { ... } }`, `factory { ... }`, `singleOf(...)`, `factoryOf(...)`, `scoped(...)`, or `startKoin { modules(module { ... }) }`. The Koin Compiler Plugin assembles annotated modules, so a DSL module loses the compile-time graph check and `verifyWeftPlugins` fails the build.

Build the Weft runtime from capability contributions with `Weft(getAll<WeftContribution>())` in a Koin definition, as in the `@Single` example above. Each capability module owns its plugin registration and reads credentials from Koin properties. Enumerating plugins with `Weft { install(Gps); install(Bluetooth) }` in app code duplicates capability registration and is a policy violation.

A `List<WeftContribution>` parameter and `getAll<WeftContribution>()` are the same aggregation: the Koin Compiler Plugin emits `getAll`. It only sees contributions registered under `WeftContribution`, so give each contribution its own distinct concrete type and expose the interface with `binds = [WeftContribution::class]`, or merge the capability Koin modules with `@Module(includes = [...])`. Never declare two `@Single` or `@Factory` definitions that both return `WeftContribution` without a qualifier: Koin keys definitions by type and qualifier, the later definition overwrites the earlier one in `InstanceRegistry`, Koin's compile-time graph check stays quiet, and the app dies at first use with `MissingWeftPluginException`. The same rule holds for `WeftNavEntry` entries. `verifyWeftPlugins` fails both mistakes with `file:line`, and `// WEFT_ALLOW_SHARED_BINDING: <reason>` or `// WEFT_ALLOW_DETACHED_CONTRIBUTION: <reason>` is the file-level opt-out with a written reason.

Resolve plugins with `weft.get<XPlugin>()` or `weft.get(XPlugin::class)`. `verifyWeftPlugins` resolves both spellings against the installed plugins and the published capability artifacts such as `GpsWeftContribution` and `KakaoMapKoinModule`, so a lookup with no matching install fails the build. Installing two design systems fails the same way, whether the second one arrives as an `install(...)` call or as a second design-system contribution.

Add one startup smoke test to the composition root: start the real Koin application, resolve `Weft`, and call `weft.get(type)` for every installed plugin type plus the collected `WeftNavEntry` list. The structural checks cannot see the assembled graph, and this test is what proves a contribution actually reached `Weft(...)`.

The only exception is configuration that genuinely exists only at runtime, such as a native app key taken from the active session. Keep that `Weft { install(...) }` in one factory and write `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>` in the file. A DSL module with no annotation equivalent uses `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>`. Both markers are file-level, need a written reason, and are accepted by `verifyWeftPlugins`.

Platform objects such as `Context` and `UIApplicationDelegate` services reach the graph as Koin properties or through a platform `@Module` in that platform's source set; they do not justify a DSL module.

App client modules live in top-level `core/<capability>` and `feature/<capability>` namespaces, mapped to Gradle projects `:core:<capability>` and `:feature:<capability>`. Use `androidApp/`, `iosApp/`, optional `composeApp/`, and `build-logic/` as the app shells and included conventions. Do not add a `shared/` wrapper directory. CMP profiles put the UI and Koin graph in `composeApp`; KMP-core profiles put Kotlin UI and the graph in `feature/home`.

Every module keeps a hierarchical AGENTS.md landmark. The project root `AGENTS.md` names the app and maps its modules, and each module directory keeps its own `AGENTS.md` that names the module and states its role, entry points and public API, dependencies and hierarchy, module rules, and verification commands. `verifyWeftAgents` fails a Weft build whose module document is missing or a placeholder. Plan one short document per module so an agent reads that module's map instead of the whole repository, and add a module only together with its landmark.

Kotlin owns app startup and `UIApplicationDelegate`-level product behavior. Keep app UI, state, and business behavior in Kotlin. Keep Swift app code to Xcode bootstrap, except for Xcode widgets/extensions and the Objective-C-visible SwiftPM SDK façade defined by the Apple bridge policy. Preserve clear Kotlin/Swift ownership boundaries.

## Produce the architecture decision

Return a concise decision with:

1. Selected profile and why the team chose its backend path.
2. Authentication issuer, PKCE callback, verifier/token storage boundary, and API token validation owner.
3. Shared and platform-specific responsibilities.
4. Module map with ownership and dependency direction.
5. Server, Supabase, external API, and Apple integration decisions when applicable.
6. Toolchain status and unanswered compatibility questions.
7. Alternatives considered and observable signals for revisiting the decision.
8. The required Ktor/Ktorfit, one Weft design system (`montage` default, `material3`, or `miuix`), Koin Annotations, and Navigation 3 dependencies in their profile-owned modules, plus any capability blocked by the allowlist.
9. The top-level `core/<capability>` and `feature/<capability>` Gradle namespaces, app shells, included `build-logic` build, convention plugins, and central version catalog.
10. Kotlin/Swift ownership boundaries and the permitted Swift target files or exceptions.

Do not treat any previous project's domain, libraries, backend, or module count as the default. Label evidence as observed, validated, or hypothetical. Ask the separate-server question when backend ownership is unknown, and ask whether any backend is needed before choosing a profile; do not silently select a path.
