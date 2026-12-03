# Choosing a project shape

KMP lets a team choose how much non-UI Kotlin code to share. CMP lets a team share Compose UI across platforms. Treat these as separate decisions.

## Six starting profiles

| Profile | Android UI | iOS UI | Shared code | Backend |
| --- | --- | --- | --- | --- |
| `kmp-core-supabase` | Kotlin UI, usually Compose Multiplatform | Kotlin UI hosted by a thin Swift bootstrap | Domain, data, and selected presentation logic | Supabase |
| `kmp-core-spring-service` | Kotlin UI, usually Compose Multiplatform | Kotlin UI hosted by a thin Swift bootstrap | Domain, data, and selected presentation logic | Spring Boot |
| `kmp-core-client-only` | Kotlin UI, usually Compose Multiplatform | Kotlin UI hosted by a thin Swift bootstrap | Domain, data, and selected presentation logic | Client-only |
| `cmp-supabase` | Compose Multiplatform | Compose Multiplatform with a thin Swift bootstrap | UI and client logic | Supabase |
| `cmp-spring-service` | Compose Multiplatform | Compose Multiplatform with a thin Swift bootstrap | Client and selected contracts | Spring Boot |
| `cmp-client-only` | Compose Multiplatform | Compose Multiplatform with a thin Swift bootstrap | UI and client logic | Client-only |

App screens and app lifecycle behavior stay in Kotlin in every profile. The UI-sharing choice and backend path are independent: each UI shape has Spring Boot, Supabase, and client-only profiles. Weft requires OAuth 2.0 Authorization Code with PKCE as its native sign-in policy; PKCE itself does not require an application backend.

## Decision flow

### 1. Decide the iOS product experience

- Does the product need an Xcode widget or extension that must stay native?
- Are there iOS-specific interaction, accessibility, or animation requirements?
- Can those requirements be implemented in Kotlin/CMP while keeping the Swift Xcode shell thin?

### 2. Choose the sharing boundary

- Start with a `kmp-core-*` profile when sharing domain/data behavior while keeping platform-specific UI implementations in Kotlin is the goal.
- Consider a `cmp-*` profile when a single UI implementation across Android and iOS helps the team deliver faster.
- A mixed strategy is valid: share selected CMP screens and keep Kotlin platform-specific UI where behavior differs.

### 3. Choose the backend path

- Ask: “Will this team operate a separate server for this product?”
- Yes: choose the Spring Boot profile matching the selected UI shape. Record server ownership, deployment, observability, incident response, data retention, and the PKCE-capable issuer.
- No, and the product needs a backend: choose the Supabase profile matching the selected UI shape. Record the project, Auth configuration, RLS policies, Edge Functions, and secret provisioning.
- Choose client-only only when the app needs no backend at all. Keep state on the device; any remote API must belong to an external service the team already depends on.

## Record these decisions

- The UI, state, domain rules, and data access that will be shared.
- Platform-specific functionality and why it remains native.
- The iOS SDK integration approach and its maturity.
- The approved direct libraries for each application module, following the [dependency policy](dependency-policy.md).
- Backend path, authentication issuer, API contract source, secret provisioning, and operational responsibility.
- Observable signals that could justify revisiting the choice, such as UI delivery bottlenecks, platform-specific code volume, or build time.

A profile is a starting structure. Do not force product features into modules that do not fit.

## Required quality baseline

All six profiles share one implementation baseline regardless of UI-sharing mode or backend: Ktor Client plus Ktorfit and Kotlin Serialization for app HTTP APIs, Koin Annotations for the app graph, exactly one Weft design system for Compose UI (Montage by default, or Material 3 / MIUIX), Navigation 3 through `weft-navigation` for app navigation, a multi-project Gradle layout, and an included `build-logic` build that supplies `weft.*` convention plugins. App client modules live in top-level `core/<capability>` and `feature/<capability>` namespaces, mapping directly to `:core:<capability>` and `:feature:<capability>` projects. A `shared/` wrapper directory is not part of this layout. The modules that own each dependency vary by profile; the libraries and build conventions do not.
