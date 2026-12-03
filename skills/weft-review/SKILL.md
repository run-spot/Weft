---
name: weft-review
description: "Review a KMP/CMP project's module boundaries, platform interop, toolchain claims, generated Weft profile, Koin Annotations graph, and Weft runtime wiring. Use for architecture reviews, before promoting a scaffold to a supported template, and when reviewing dependency injection or app startup wiring inside an otherwise ordinary feature change."
---

# Weft Review

Review a project against its recorded Weft profile and current architecture guidance. This is a focused architecture review, not a general code-quality audit. If a Weft checkout is available, consult docs/architecture for profile rationale and current status, especially dependency-policy.md and apple-interop.md.

When the Weft CLI is available, run `python3 scripts/weft.py verify --project <path>` for a generated project. Then inspect relevant build files and platform entry points. If the CLI is unavailable, perform the manual checks below and say that structural CLI validation was not run.

Inventory every Swift source file in app targets and classify it as an Xcode bootstrap, widget/extension, or Objective-C-visible SDK façade. Reject Swift-owned delegate behavior, app screens, app state, or business rules as blocking architecture violations.

Check:

- Every Weft app must choose Spring Boot, Supabase, or client-only and record the matching backend in WEFT.md. Client-only uses `backend: none` and generates no Weft-operated backend.
- App client modules are top-level `core/<capability>` and `feature/<capability>` projects mapped to `:core:<capability>` and `:feature:<capability>`; no `shared/` wrapper directory is present.
- Native app authentication follows OAuth 2.0 Authorization Code with PKCE. Treat that as Weft policy, not as a protocol requirement for a backend; for Spring, identify the PKCE-capable issuer; for Supabase, verify Supabase Auth and RLS boundaries; for client-only sign-in, identify the external issuer.
- Shared and native responsibilities match the selected profile.
- Android application setup and KMP Android library setup are separate where required by AGP 9+.
- commonMain APIs do not expose Android or Apple SDK types.
- SwiftPM import, framework export, and reverse implementation are described as separate paths.
- Client-only profiles include neither a server nor a Supabase module. Spring Boot profiles include `serverApp/` and a server feature; Supabase profiles include the `supabase/` project boundary.
- Every direct application dependency is in `harness/dependency-policy.json`; report any unapproved or unparsed dependency as a blocking policy violation.
- Every app contains the required Ktor Client/Ktorfit/Kotlin Serialization, Koin Annotations/Compiler Plugin, one Weft design system, and Navigation 3 dependencies in their profile-owned modules. Exactly one design system is allowed: `:weft-designsystem:montage`, `:weft-designsystem:material3`, or `:weft-designsystem:miuix`. When the choice is unspecified, the design system defaults to Montage (`:weft-designsystem:montage`). A second design-system leaf or a second `install(...)` is blocking; `verifyWeftDependencies` and `verifyWeftPlugins` report it. Declaring or importing montage-kmp, Compose Material/Material3, or MIUIX directly in an app or feature module is a policy violation; screens use the `Weft*` components and `WeftTheme` tokens from `:weft-core`.
- The composition root uses Koin Annotations only: `@Module`, `@ComponentScan`, `@Configuration`, `@Single`, and `@Factory`. A hand-written Koin DSL module (`module { single { ... } }`, `factory { ... }`, `singleOf`) or `startKoin { modules(module { ... }) }` is blocking, and `verifyWeftPlugins` reports it.
- The Weft runtime is built from capability contributions: `Weft(getAll<WeftContribution>())` or `@Single fun weft(contributions: List<WeftContribution>)`. Enumerating `install(...)` in app code is blocking unless the file records a runtime-only configuration with `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`.
- Every contribution has its own distinct concrete type bound with `binds = [WeftContribution::class]` (or the capability modules are merged with `@Module(includes = [...])`). Two unqualified definitions that both return `WeftContribution`, or a contribution registered only under its own type while the app aggregates with `getAll`, is blocking; `verifyWeftPlugins` reports a shared binding or a detached contribution unless the file carries `// WEFT_ALLOW_SHARED_BINDING: <reason>` or `// WEFT_ALLOW_DETACHED_CONTRIBUTION: <reason>`.
- Plugin lookups use `weft.get<XPlugin>()` or `weft.get(XPlugin::class)`, and each resolved type is installed by an `install(...)` call or a published contribution such as `GpsWeftContribution` or `KakaoMapKoinModule`. A lookup with no matching installation is blocking.
- The composition root ships a startup smoke test that starts the real Koin application and resolves every installed plugin type and `WeftNavEntry`. Without it nothing proves that the contributions reached `Weft(...)`.
- Every Gradle project module has a hierarchical AGENTS.md landmark: the project root `AGENTS.md` maps the modules, and each module's own `AGENTS.md` names the module and covers its role, entry points and public API, dependencies and hierarchy, module rules, and verification commands. A missing, misnamed, or placeholder document is blocking; `verifyWeftAgents` reports it.
- The app is a Gradle multi-project build with an included `build-logic` build, a central version catalog, and a `weft.*` convention plugin applied in every Gradle project module.
- Navigation 3 is the only navigation policy: each feature module owns `@Serializable` `NavKey` routes and a `@Factory` `WeftNavEntry`, the presentation module collects them with `getAll<WeftNavEntry>()` and renders `WeftNavHost`, and the `WeftNavTransitions` push, pop, and predictive specs are used unless a recorded decision overrides them. A second navigation library is blocking.
- Preview every UI composable: each concrete `@Composable` in scanned sources has `@Preview @Composable` coverage with deterministic sample data, or a function-level `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` with an adjacent reason comment. `verifyWeftPlugins` reports missing coverage as blocking, and preview code contains no network calls or production credentials. The scanner checks coverage structure, not fake-data or network safety.
- Weft app conventions enable dependency verification by default; a missing required library, convention, or module boundary is blocking.
- Kotlin owns iOS app startup/delegate behavior, screens, and app logic. Swift is limited to a thin Xcode bootstrap, native widgets/extensions, or the Objective-C-visible SDK façade.
- A Swift-only SDK bridge uses a minimal Objective-C-visible SwiftPM façade imported into KMP, with the Kotlin wrapper published as a Weft Maven artifact.
- Claimed supported versions have official compatibility sources and successful Android/iOS CI evidence.
- The project is not called build-ready unless Android and iOS builds have been verified.

Do not waive the dependency allowlist or Swift implementation policy as a recommendation. Report violations with file paths and impact. Keep observations separate from open compatibility evidence.
