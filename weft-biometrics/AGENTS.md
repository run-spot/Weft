# `:weft-biometrics` Library

## Role

`weft-biometrics` gives a Weft app the platform biometric prompt and a platform secure store in one
capability. It is published as `run.thespot.weft:weft-biometrics` and covers Android
(`androidx.biometric` `BiometricPrompt` over the Android Keystore) and iOS (`LAContext` and Keychain
generic-password items through the `WeftBiometricsKit` Swift façade). Desktop JVM and Web report the
capability as unsupported and refuse to pretend: Desktop authentication returns `Unsupported` and
Web authentication does the same, because WebAuthn is a different ceremony with its own credential
model.

The module owns the prompt lifecycle and the store envelope, not the app's lock policy. A screen
decides when to prompt, what copy to show, and what a successful match unlocks; the app also owns
the Info.plist `NSFaceIDUsageDescription` and any product rule about how often to ask.

The plugin is installed once through `Weft { install(Biometrics) { ... } }` and exposes one
`BiometricsPlugin`: report `capability()`, `authenticate(request)`, and read or write through
`secureStore`. Android needs two startup calls — `initializeWeftBiometrics(context)` and
`attachWeftBiometricsActivity(fragmentActivity)` from the prompting screen — because
`BiometricPrompt` requires an Activity and the Weft graph is built before one exists.

## Entry points

- `Biometrics.kt` — the `Biometrics` plugin, `BiometricsConfig` (`secureStoreName`), and the
  `BiometricsPlugin` contract (`capability`, `authenticate`, `secureStore`).
- `BiometricCapability.kt` — `BiometricAvailability`, `BiometricStrength`, `BiometricKind`, and
  `BiometricCapability` with `isAvailable` and `supportsStrongBiometrics`.
- `BiometricPromptRequest.kt` — the prompt copy and its `allowDeviceCredential` /
  `confirmationRequired` flags, plus the Apple single-reason assembly.
- `BiometricResult.kt` — `BiometricResult` (`Succeeded`, `Canceled`, `Failed`), `BiometricFailure`,
  `BiometricFailureReason`, and `BiometricException`.
- `SecureStore.kt` — the `SecureStore` contract and states, key validation, `InMemorySecureStore`,
  and the unsupported store used by Web.
- `androidMain` — `initializeWeftBiometrics(context)`, `attachWeftBiometricsActivity(activity)`,
  `detachWeftBiometricsActivity(activity)`, the `androidx.biometric` prompt adapter, and
  `EncryptedPrefsSecureStore`.
- `iosMain` — the plugin over `WeftBiometricsKit`, and the Keychain store behind `SecureStore`.
- `jvmMain` — `desktopBiometricsPlugin(secureStore)` with an explicit unsupported prompt.
- `wasmJsMain` — the unsupported Web runtime and store.
- `koin/` — the `WeftContribution` that installs `Biometrics`.
- `iosInterop/WeftBiometricsKit` — the Objective-C-visible `LAContext` and Keychain façade with its
  Swift tests.

## Dependencies and hierarchy

This leaf depends on `:weft-core` for the plugin contract, Koin annotations for its contribution,
and `kotlinx-coroutines-core` because the prompt is a cancellable suspend call. Android adds
`androidx.biometric:biometric`, which brings the Fragment it needs; iOS imports the
`WeftBiometricsKit` Swift package — the checked-in package under `iosInterop/WeftBiometricsKit`
during in-repository builds (a `-SNAPSHOT` `VERSION_NAME`) and
`https://github.com/run-spot/Weft.git` at the release tag for release builds — and the root
`Package.swift` catalog carries the same sources for a remote consumer. No other Weft leaf depends
on this module. It sits under [the repository guide](../AGENTS.md) and is aligned by `:weft-bom` in
the coordinated release.

## Platform boundaries

- `commonMain` — capability, request, result, and store models plus the plugin contract. No
  `Context`, `FragmentActivity`, `KeyStore`, `LAContext`, `SecItem`, or DOM type appears here.
- `androidMain` — `BiometricPrompt` through `androidx.biometric`, capability from
  `BiometricManager.canAuthenticate`, and `EncryptedPrefsSecureStore`: AES-256-GCM values in a
  private `SharedPreferences` file whose 256-bit key lives in the Android Keystore.
- `iosMain` — `WeftBiometricsKit` owns `LAContext.canEvaluatePolicy`/`evaluatePolicy` and every
  `SecItem` call; this adapter maps its codes to the shared reasons. Stored bytes cross the
  boundary as hexadecimal so no Foundation type is exported.
- `jvmMain` — no prompt runtime; the store is the app's `SecureStore`, defaulting to memory.
- `wasmJsMain` — the prompt and the store report `Unsupported`.

## Rules

- Keep the module inside its release gate: publish only with a remote SwiftPM source, and keep the
  root `Package.swift` product current when the façade changes.
- Keep platform SDK types out of `commonMain`; only a platform source set may import them.
- Never invent prompt copy. The request carries the app's strings, and Android's fallback negative
  button comes from `android.R.string.cancel`, never a hard-coded English label.
- A successful prompt is user presence, not an entitlement. The app decides what an unlocked state
  allows, and the module stores nothing about that decision.
- The secure store is not biometric-bound in this version. Values are protected at rest by the
  Keystore or `kSecAttrAccessibleWhenUnlockedThisDeviceOnly`; binding an item to a prompt's
  `CryptoObject` / `SecAccessControl` is the next milestone and must not be claimed before it ships.
- Desktop and Web must stay honest: authentication fails with `Unsupported`, and Web writes fail
  instead of returning an empty value. A `false` `isPersistent` store must never hold a shipped
  secret.
- Android holds the prompting Activity weakly and detaches it in `onDestroy`; the plugin never
  retains an Activity across screens.
- Cancellation dismisses the Android prompt; an Apple prompt cannot be dismissed from Kotlin, so
  cancellation only stops waiting and the platform prompt closes on the user's next action.
- Do not stage a Maven Central release before the device and consumer validation in the roadmap.

## Verification

```bash
./gradlew :weft-biometrics:compileKotlinJvm :weft-biometrics:compileKotlinWasmJs :weft-biometrics:jvmTest
./gradlew :weft-biometrics:compileKotlinAndroid
./gradlew :weft-biometrics:linkDebugFrameworkIosArm64 :weft-biometrics:compileTestKotlinIosSimulatorArm64
swift test --package-path weft-biometrics/iosInterop/WeftBiometricsKit
./gradlew :weft-biometrics:check
./gradlew verify   # root verification, including the BOM and publication metadata
```

`check` runs the shared, Desktop, and iOS unit tests plus the module landmark, plugin, and target
verifiers. The iOS framework link proves the `LAContext` and `SecItem` import on a macOS host; it
does not prove a live prompt or a Keychain round trip, which need a device and an enrolled
biometric. No test writes to the real Keychain or the Android Keystore.
