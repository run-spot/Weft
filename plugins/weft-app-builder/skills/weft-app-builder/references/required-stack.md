# Weft Required App Stack

Every Weft app profile uses the same libraries and build boundaries. Versions remain a separately verified toolchain decision.

## Libraries

| Responsibility | Required baseline |
| --- | --- |
| HTTP | `io.ktor:ktor-client-core`, `io.ktor:ktor-client-okhttp` for Android, `io.ktor:ktor-client-darwin` for Apple targets, and `io.ktor:ktor-serialization-kotlinx-json` |
| Typed API generation | `de.jensklingenberg.ktorfit:ktorfit-lib-light`, the Ktorfit Gradle plugin, and KSP |
| App dependency injection | `io.insert-koin:koin-core`, `io.insert-koin:koin-annotations`, and `io.insert-koin.compiler.plugin` |
| Compose design system | `run.thespot.montage:montage-kmp` |

Do not use the deprecated Koin KSP processor. Ktorfit uses KSP; Koin uses its Compiler Plugin. Check their compatibility independently when selecting versions.

## Module ownership

- CMP profiles put the network layer in `shared/core`, and the UI plus Koin composition root in `composeApp`.
- KMP-core profiles put the network layer in `shared/core`, and Kotlin UI plus the composition root in `shared/feature`.
- Declare each product dependency in the module that uses it. Convention plugins standardize build configuration and must not hide app dependencies from Weft verification.
- Every Gradle project module applies a `weft.*` convention plugin. The included `build-logic` owns Ktorfit/KSP, Koin Compiler Plugin, Kotlin/KMP, Compose, test, and Android conventions.
- Keep Weft capability registration in `:weft-core`'s `WeftConfig`. App Koin definitions aggregate capability `WeftContribution` values; the core library stays Koin-free.

## Project boundary

Each profile is a Gradle multi-project build with a root version catalog at `gradle/libs.versions.toml` and an included `build-logic` build. Preserve the distinct Android and iOS entry points required by the selected profile. Apply the strict direct-dependency allowlist and reject dependencies outside its approved coordinates.

Every Weft app profile selects Spring Boot or Supabase and uses OAuth 2.0 Authorization Code with PKCE for native sign-in. A self-operated server selects Spring Boot; otherwise use Supabase. Keep provider secrets and privileged keys out of client code.
