# `:weft-gradle-plugin`

## Role

`:weft-gradle-plugin` is the published Gradle plugin that keeps a Weft app honest about its
capability wiring. Apply it to an app or shared module:

~~~kotlin
plugins {
    id("run.thespot.weft.verify")
}
~~~

It registers five tasks and the `weft { }` extension:

| Task | Network | Wired into `check` | Purpose |
| --- | --- | --- | --- |
| `verifyWeftPlugins` | no | yes | Every required `.get<T>()` has an installed plugin or configured `installedTypes` entry, every credential literal in an `install(...)` block is real, every concrete composable has preview coverage, exactly one design system is installed, and no secret or privileged credential ships in client code |
| `verifyWeftAgents` | no | yes | Every Weft-managed module keeps a hierarchical `AGENTS.md` landmark with the sections an agent needs |
| `verifyWeftTargets` | no | yes | Every declared platform target (`android`, `ios`, `desktop`, `wasm`; aliases `jvm`, `web`) has its convention, source set, compile task, entry points, `AGENTS.md` mention, and target-scoped HTTP engines |
| `verifyWeftDependencies` | no | only with `weft { enforceDependencyWhitelist = true }` | Every declared dependency is on the Weft allowlist, and Compose Resources is at least `weft { minimumComposeResourcesVersion }` |
| `verifyWeftHealth` | yes | no | Every configured and module-declared health check answers correctly |

The split is deliberate: `check` must pass in an offline sandbox and on every pull request, while a
credential probe needs the provider. A release job or a developer runs `./gradlew verifyWeftHealth`.
The generic plugin keeps dependency verification opt-in so an existing build keeps its current
dependency set until it adopts the policy. Weft app convention plugins enable the check by default.

## Entry points

- `WeftGradlePlugin` registers the `weft { }` extension and the `verifyWeftPlugins`, `verifyWeftAgents`, `verifyWeftTargets`, `verifyWeftDependencies`, and `verifyWeftHealth` tasks.
- `WeftPluginsVerifyTask`, `WeftAgentsVerifyTask`, `WeftTargetsVerifyTask`, `WeftDependenciesVerifyTask`, and `WeftHealthCheckTask` each hold one check, and `analysis/` holds the Gradle-free scanners they call.
- An app applies the plugin by id `run.thespot.weft.verify`.

## `verifyWeftPlugins`

Scans Kotlin sources (default `src`, excluding build output, generated code, and test source sets)
and reports:

- **Missing capability**: a `.get<T>()` call on a Weft receiver (`weft`, `LocalWeft.current`, and
  anything ending in those) whose `T` is not provided by a scanned `install(...)` or the configured
  `installedTypes` metadata. `getOrNull<T>()` is an optional lookup and is ignored. The failure names
  the type and every `file:line` that resolves it. Contributions compiled into dependency artifacts
  are not source-scanned, so Koin consumers list those capability types in `installedTypes`.
- **Empty or placeholder credential**: an `install(...)` configuration block assigning a blank
  string, or an obvious placeholder such as `TODO`, `CHANGE_ME`, `YOUR_...`, `example`, to a
  credential-like property (`key`, `token`, `secret`, `clientId`, `url`, `uri`, `endpoint`, ...).
  Values that are computed at runtime are skipped rather than guessed.
- **Missing Compose preview**: a concrete function annotated with a recognized `@Composable`
  identity lacks `@Preview` coverage. The failure names the composable and `file:line`, shows a
  `@Preview @Composable` wrapper example, and states the function-only suppression contract.

### Compose preview rule

Every concrete `@Composable` is preview-required; the check deliberately fails closed because the
structural scanner cannot tell whether a body renders UI. A target is covered when it carries
`@Preview` itself (with `@Composable`), or when a scanned `@Preview @Composable` function directly
calls its unqualified name and that name belongs to exactly one function declaration across the
scanned sources, resolved by same-package visibility or a direct explicit import. Qualified calls,
wildcard-only cross-package calls, conflicting imports, and same-name overloads or owners never
count. Abstract, `expect`, and declaration-only composables are not targets.

Recognized annotation identities are `androidx.compose.runtime.Composable`,
`androidx.compose.ui.tooling.preview.Preview`, and the legacy
`org.jetbrains.compose.ui.tooling.preview.Preview`, whether written fully qualified or through a
direct import, an import alias, or a source `typealias` chain that resolves to one of them. A
direct import or alias of a non-Compose annotation is ignored. An unresolved source-declared
typealias used as an annotation fails with an unsupported-alias finding that names the alias and
recommends the canonical Compose spelling. External library typealiases cannot be resolved and are
outside the guarantee, so consumers write canonical imports.

A target that cannot render in a preview takes `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` on that
function only. The suppression counts only when the immediately preceding source line is
`// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` with a non-empty reason; a blank line or another
comment in between invalidates it, and file-level suppression is rejected. The successful lifecycle
message reports how many composables and previews were analyzed.

Resolution of `install(NaverMap)` to `MapPlugin` uses, in order: an explicit
`override val type: KClass<MapPlugin> = MapPlugin::class`, the second type argument of a
`WeftPlugin<TConfig, TPlugin>` supertype, and the build's `pluginTypes` map for plugins declared
outside the scanned sources.

## Secret and privileged-credential blocking

The same offline task rejects a value that must never reach a client build. It scans each Kotlin
file as written, because the values live in string literals and a key left in a comment is still a
leaked key:

- **Supabase `service_role` JWT**: a JWT literal is decoded only far enough to read its `role` claim.
  `service_role` fails immediately; the public `anon` role is allowed, and a token without a `role`
  claim is left alone.
- **Provider secret tokens**: `sk-...` (OpenAI/Stripe style, including `sk-proj-...`), `ghp_`,
  `gho_`, `github_pat_`, `AKIA` + 16 characters, `xox[baprs]-`, and
  `-----BEGIN ... PRIVATE KEY-----` blocks.
- **Forbidden client properties** in an `install(...)` block, Koin `@Property` / `@PropertyValue`,
  or Koin `properties(mapOf(...))`: `serviceRole`, `serviceRoleKey`, `adminKey`, `secretKey`,
  `privateKey`, `clientSecret`. A property is rejected whether its value is a literal or read from
  the environment, because handing the app a privileged credential is the design error, not the
  literal.

**Strict masking**: no message, log line, or exception may contain the value. A finding reports
`file:line`, the category (for example `Supabase service_role JWT` or `Secret token prefix (sk-)`),
and the guidance `Sensitive keys must not be placed in client code or chat; move them to Supabase
Edge Functions (supabase secrets set).` The analyzer keeps no copy of the value, so the report cannot
leak one by accident.

`verifyWeftHealth` masks too: a provider that echoes the key it was sent in an error body, and a URL
that carries one as a query parameter, are redacted before the report is printed.

## `verifyWeftAgents`

Each Weft-managed module keeps a hierarchical `AGENTS.md` at its directory root. The project root
`AGENTS.md` maps every module, and a module document names its module and answers, in order, what an
agent needs before reading code:

- **Role** — what this module owns and what belongs elsewhere.
- **Entry points and public API** — the files and types to read first, and what the module exposes.
- **Dependencies and hierarchy** — what the module depends on and what depends on it. A working
  relative link to the parent `AGENTS.md` (`../AGENTS.md`, `../../AGENTS.md`) satisfies this section
  on its own, which is what keeps the documents a chain rather than a set.
- **Rules** — the constraints that hold inside this module.
- **Verification** — the commands that prove this module.

The point is cost: an agent loads one module's map instead of the whole repository, so its context
and tokens go into the work instead of orientation.

The check is structural and forgiving about wording. A heading at any level satisfies a section when
it contains one of the section's keywords (`role`/`purpose`, `entry`/`api`/`structure`/`source`,
`depend`/`parent`/`child`/`leaves`, `rule`/`constraint`/`invariant`, `verif`/`check`/`test`), so
`## Milestones` does not cost anything and `## Platform boundaries` counts where it applies. It
fails a module when:

- the document is missing;
- the first line is not a `# ...` title naming the module (in any of the forms `:core:network`,
  `core/network`, or `network`);
- the document describes the module in fewer than 200 characters outside headings and code, which
  rejects a stub that only repeats the module name (`TODO` and `TBD` lines do not count);
- a relative `AGENTS.md` link does not resolve to a file;
- a section is missing.

The failure names the module, every missing part, and the contract. `verifyWeftAgents` is offline
and inside `check`, so it cannot be skipped by a merge. A generated or vendored Gradle module that
cannot carry its own document disables the rule explicitly:

~~~kotlin
weft {
    requireModuleAgents = false
}
~~~

## `verifyWeftDependencies`

The task enforces the direct-dependency allowlist from `harness/dependency-policy.json`. It reads the
dependencies declared in this module and fails on an `group:name` that no rule approves:

~~~kotlin
weft {
    enforceDependencyWhitelist = true       // also run with `check`
    allowedDependencyGroups.add("de.mypkg") // approve a group, or the whole family with `de.mypkg.*`
    allowedDependencies.add("io.ktor:ktor-client-okhttp") // approve one exact module
    minimumComposeResourcesVersion = "1.12" // the Web reader floor; "" turns the rule off
}
~~~

- A declared `org.jetbrains.compose.components:components-resources` older than `minimumComposeResourcesVersion` fails with both versions and the configuration that declares it. The reader bundled with Compose 1.10 copies fetched bytes with a `@JsFun` body that dereferences `wasmExports`, which the Kotlin 2.5.0 Web glue no longer defines, so a Web page that reads any resource (a design-system font, an icon) stayed blank. The default floor is the version the design-system leaves declare (1.12); a platform-managed dependency has no version of its own and is not judged.

- Direct `androidx.compose.material*`, `org.jetbrains.compose.material*`, `run.thespot.montage`, and `top.yukonga.miuix` groups are forbidden in an app or feature module, including Material 3 and material-icons. `requireDesignSystemForComposeUi` defaults to true and requires exactly one `run.thespot.weft:weft-designsystem-*` leaf alongside Compose UI-layer coordinates; a second leaf fails the build. A `:weft-designsystem:*` leaf is the only module that may declare its underlying UI library, and it sets `designSystemModule` (the plugin does this from the project path). A legitimate UI-foundation library may disable the requirement explicitly; exact-coordinate exceptions use `allowedDependencies`.
- The default groups include `run.thespot.montage`, `top.yukonga.miuix`, and `de.jensklingenberg.ktorfit` for the design-system leaves and the required
  Weft app stack, as well as the existing Weft and platform groups. The underlying design-system groups are approved so a leaf passes; the forbidden-rule above still blocks them in an app or feature module.
- A module may declare at most one `run.thespot.weft:weft-designsystem-*` artifact or one `:weft-designsystem:*` project dependency; two fail with both coordinates and their configurations. `verifyWeftPlugins` separately fails source that installs two design systems, with the `file:line` of each rejected installation.
- An `allowedDependencyGroups` entry approves its own group and any dotted child, so `io.ktor`
  covers `io.ktor.client.core`; an entry ending in `.*` approves the whole family, as `androidx.*`
  does. The default list is `run.thespot.weft`, `org.jetbrains.kotlin`, `org.jetbrains.compose`,
  `org.jetbrains.androidx.lifecycle`, `org.jetbrains.androidx.navigation3`,
  `org.jetbrains.androidx.navigationevent`, `org.jetbrains.kotlinx`, `io.ktor`, `io.insert-koin`,
  `androidx.*`, and `com.google.*`; `allowedDependencies` is empty by default. The
  `org.jetbrains.androidx.*` entries approve the Navigation 3 host and ViewModel-store decorator.
- Only declared external modules are inspected: project and file dependencies have no Maven
  coordinate, and an approved library may bring any transitive dependency its API needs. Test source
  sets are skipped because they do not ship with the app.
- The task runs on request at any time; wiring it into `check` is the explicit step that applies the
  policy to a module.

## `verifyWeftHealth`

Aggregates every probe in one run:

1. `weft { healthCheck("name") { url = ...; header("apikey", ...) } }` entries from the build.
2. Literal `WeftHealthCheck(...)` declarations in the scanned sources, which is how a capability
   library reports the endpoint it owns.
3. Probes derived from literal credentials in `install(...)` blocks: Supabase
   (`url` + `anonKey` → `<url>/auth/v1/health` with `apikey`) and Kakao (`restApiKey`/`apiKey`/
   `appKey` → the Local API address search with `Authorization: KakaoAK <key>`).

A blank credential fails before any request is sent; a 401/403 is reported as a rejected credential;
another non-2xx status or an unreachable host fails with the reason. Every check runs, so one run
shows all broken credentials.

The endpoint contract lives in `:weft-core`: `WeftHealthCheck` and `WeftPlugin.healthCheck`. Each
capability module knows its provider's URL and headers, so it declares the probe and the Gradle
plugin only collects and runs them.

## Rules

- Keep `verifyWeftPlugins` offline and deterministic: no network, no provider SDK, no Gradle worker
  that needs a device. `check` depends on it.
- Keep `verifyWeftAgents` structural and cheap: it reads one file in the project directory, never
  walks the repository, and never rewrites the document. Its message has to be fixable by the agent
  that hit it.
- Keep `verifyWeftHealth` out of `check`; it reaches the network and needs real credentials.
- Never put a detected secret, a header value, or a token from a response into a message. Report the
  category and `file:line`, and mask anything else that is printed.
- Keep `verifyWeftDependencies` opt-in for generic plugin consumers; Weft app convention plugins
  turn it on by default. A library that is missing from the allowlist is a policy decision, not
  something the generic plugin should impose on a build that never adopted the policy.
- Do not hard-code vendor knowledge in a second place. A new provider belongs in its capability
  module as a `WeftHealthCheck`, with a derived fallback only when the credential is written
  literally in an `install(...)` block.
- Treat unreadable values as unknown, not as failures: interpolation, variables, and calls are
  skipped so the checks never invent a false positive.
- Keep the analyzer independent of Gradle types (`run.thespot.weft.gradle.analysis`) so it stays
  unit-testable without a Gradle build.

## Verification

- `./gradlew :weft-gradle-plugin:test`
- `./gradlew :weft-gradle-plugin:validatePlugins`
- `./gradlew :weft-gradle-plugin:check`
- `./scripts/verify.sh` (repository language, docs, and links)
