# `:weft-login` Library

## Role

`weft-login` publishes a Kotlin-first Supabase Auth capability at `run.thespot.weft:weft-login`, version-aligned by `:weft-bom`. It targets Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`), implementing OAuth Authorization Code with PKCE, platform session storage across all four targets, and Android Restore Credentials using Supabase's passkey endpoints.

## Entry points

- `WeftLogin.kt` exposes sign-in, callback exchange, refresh, and sign-out; `LoginModels.kt` holds the session, user, and typed-error models plus the storage contracts (`LoginStorageAvailability`, `StatefulLoginStorage`, `StatefulLoginPlugin`); `LoginStorageDecision.kt` holds the pure availability and write-policy decisions the platform stores share; `Sha256.kt` provides the shared pure-Kotlin FIPS 180-4 SHA-256 digest used across every target.
- `AndroidLoginPlatform.kt` and `IosLoginPlatform.kt` implement protected mobile storage and the Android Restore Credentials path.
- Public storage API: `LoginStorage` stays three members for compatibility. `StatefulLoginStorage` adds `availability()`, and `StatefulLoginPlugin` adds `storageAvailability`, `migrateStorage`, and `releaseStorage` on a sub-interface so `LoginPlugin` keeps its six members. Apps opt in with `weft.get<LoginPlugin>() as? StatefulLoginPlugin`; a `getOrNull<StatefulLoginPlugin>()` lookup never resolves because the registry key is `LoginPlugin::class`.
- `JvmLoginPlatform.kt` exposes `JvmLoginStorage` (owner-only JSON file under `${user.home}/.weft/login`) and the OkHttp client engine; `WasmLoginPlatform.kt` exposes `WasmLoginStorage` (`window.localStorage`), Web Crypto randomness, and the Ktor `Js` client engine.
- `koin/` publishes the Supabase contribution and the named properties it reads.

## Dependencies

- Depends on: `:weft-core`, Ktor (`ktor-client-okhttp` on Android and JVM, `ktor-client-darwin` on iOS, `ktor-client-js` on `wasmJs`), and Kotlin Serialization; it does not depend on a Supabase SDK.
- Depended on by: apps that sign users in; feature modules read the session through the app composition root.
- Hierarchy: this leaf sits under [the repository guide](../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** complete. Applies `weft.kmp-library` and `weft.kmp-desktop` for Android, iOS, Desktop JVM 17, and `wasmJs` targets.
- **M1 — Public contract:** complete for the Supabase path. Defines user/session models, PKCE OAuth requests and callbacks, storage, refresh, sign-out, and typed Auth errors.
- **M2 — Platform adapters:** implementation present. Android uses Credential Manager and Android Keystore-backed encrypted storage; iOS uses the Keychain; Desktop uses owner-only user-profile JSON files; Web uses `window.localStorage`. Every store implements `StatefulLoginStorage`: Android reports a missing key, a locked device, and unreadable bytes separately, iOS probes `SecItemCopyMatching`, Desktop checks the file and directory permissions, and Web writes and removes a scratch entry. Supabase Auth REST requests use Ktor inside this artifact.
- **M3 — Release candidate:** pending Supabase-project validation, device restore/sign-out checks, callback integration in separate Android/iOS consumers, and provider compatibility review.

## Rules

- Keep `Context`, `Activity`, `UIViewController`, provider SDK types, and platform URLs out of `commonMain`.
- Keep app integrations on the approved Ktor/Ktorfit allowlist. Do not require a Supabase SDK in consumer apps.
- Never require a confidential OAuth client secret in the client API. Supabase publishable keys are allowed; secret and `service_role` keys are not.
- Expose a Koin `WeftContribution` for `WeftLogin`; read only the Supabase URL, publishable key, and callback URI from named Koin properties.
- Keep PKCE verifiers and session tokens in platform storage; Supabase Auth owns OAuth state, which the client must not override. Never log auth material or commit credentials.
- Never delete stored values to recover from a failed read. The Android store keeps its file when the key is invalidated, the protection is locked, or the bytes are corrupt; `decideAvailability` and `decideWritePolicy` turn the shape of the failure into a public answer (locked stores are left untouched, unreadable data may be replaced).
- Report a storage that cannot be read as `Locked` or `Unsupported` from `initialize` instead of throwing, and keep decode errors (`invalid_response`, `session_invalid`) as their own `LoginException`.
- Document desktop and browser storage boundaries honestly: `JvmLoginStorage` relies on the OS user profile, owner-only POSIX file permissions (`rwx------` / `rw-------`), and full-disk encryption; `WasmLoginStorage` stores unencrypted entries in `window.localStorage` where XSS is the effective boundary.
- Keep Web Crypto (`crypto.getRandomValues`) as the only random source on `wasmJs`; never fall back to `Math.random()`. Keep SHA-256 in `commonMain` (`Sha256.kt`) rather than introducing a divergent browser implementation.
- Android Restore Credentials remain Android-only, require API 28 or newer and a compatible credential provider, and must keep standard OAuth available as the fallback.
- Create the Android restore credential after sign-in, attempt restore on first launch when no local session exists, and clear the OS credential on sign-out.
- Supabase Passkey Auth is experimental. Keep that maturity visible in user documentation and recheck its REST contract before a release.
- The generic PKCE OIDC adapter for Spring-backed profiles remains future work.
- Do not release the module until M3 and the root Gradle verification requirements are complete.

## Verification

- Compile all targets and run JVM/common tests with `./gradlew :weft-login:compileCommonMainKotlinMetadata :weft-login:compileAndroidMain :weft-login:compileKotlinIosArm64 :weft-login:compileKotlinJvm :weft-login:compileKotlinWasmJs :weft-login:jvmTest`.
- `./gradlew :weft-login:check :weft-biometrics:check` — `StorageAvailabilityDecisionTest` and `LoginStorageBindingTest` run on the JVM; the platform exception classifiers need a device.
- `./gradlew :weft-login:checkPomFileForKotlinMultiplatformPublication :weft-login:checkPomFileForJvmPublication :weft-login:checkPomFileForWasmJsPublication`

Do not publish artifacts without an explicit release request. See [`docs/architecture/login.md`](../docs/architecture/login.md) for provider configuration and consumer integration.
