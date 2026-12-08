# Biometrics and the platform secure store

`weft-biometrics` answers two questions an app with a secret asks: can this device confirm that the
person in front of it is the owner, and where does the secret live while it is not in use. The
module keeps the platform prompt and the platform store side by side because a screen normally needs
both — prompt, then read — but it joins them only through the app's own rule.

```text
BiometricPromptRequest ──► BiometricsPlugin.authenticate ──► BiometricResult
BiometricsPlugin.capability  ──► BiometricCapability (before prompting)
BiometricsPlugin.secureStore ──► SecureStore.put/get/remove/clear
```

## What each platform provides

| | Android | iOS | Desktop JVM | Web (`wasmJs`) |
| --- | --- | --- | --- | --- |
| Prompt | `androidx.biometric.BiometricPrompt` | `LAContext.evaluatePolicy` | `Unsupported` | `Unsupported` |
| Biometric classes | `BIOMETRIC_STRONG`, `BIOMETRIC_WEAK` | every enrolled `LABiometryType` | — | — |
| Device credential fallback | `DEVICE_CREDENTIAL` authenticator when asked | `deviceOwnerAuthentication` policy when asked | — | — |
| Store | AES-256-GCM in a private `SharedPreferences` file, key in the Android Keystore | Keychain generic-password item, `kSecAttrAccessibleWhenUnlockedThisDeviceOnly` | app-supplied `SecureStore`; memory by default | refuses reads and writes |

The Android capability answers from `BiometricManager.canAuthenticate`, which is the only way to
learn about enrollment, and names the sensor from `PackageManager` hardware features, because
`BiometricManager` does not report which biometric is enrolled. The Apple capability answers from
`LAContext.canEvaluatePolicy` and `LAContext.biometryType`; `Face ID` and `Touch ID` are strong
class, and an Apple device with no biometric enrollment but a passcode reports `NotEnrolled` with
`deviceCredentialAvailable = true`.

## Prompt lifecycle

- `authenticate` suspends until the platform prompt ends. Cancelling the calling coroutine dismisses
  the Android prompt (`BiometricPrompt.cancelAuthentication`). An Apple prompt cannot be dismissed
  from Kotlin; cancellation stops waiting and the system prompt closes on the user's next action.
- Android keeps the prompt open after a non-matching sample, so `onAuthenticationFailed` is not a
  result and the call keeps waiting. A closed prompt is reported once through `onAuthenticationError`.
- `BiometricResult` separates a dismissal (`Canceled`) from a failure that could not run (`Failed`).
  Both carry a `BiometricFailure` with a normalized reason and the platform message for logs.
- The prompt copy is the app's: `title`, `subtitle`, `description`, and `cancelLabel`. Android's
  biometric-only prompt requires a negative button, so a missing `cancelLabel` falls back to
  `android.R.string.cancel` instead of a hard-coded English string. Apple takes a single reason, which
  the adapter assembles from the non-blank parts.

## Secure store envelope

`SecureStore` keeps opaque bytes under an app-chosen key, and its platform implementations protect
those bytes at rest:

- **Android** — `EncryptedPrefsSecureStore` generates a 256-bit AES key in the Android Keystore
  under `weft-biometrics:<store name>`, encrypts each value with AES/GCM/NoPadding and a fresh
  96-bit IV, and stores `iv:ciphertext` as Base64 in the private `SharedPreferences` file. A
  `KeyPermanentlyInvalidatedException` surfaces as `KeyInvalidated`, and the key and ciphertexts are
  dropped so the app can write the value again. The module deliberately does not use
  `androidx.security:security-crypto`: `EncryptedSharedPreferences` is deprecated and would bring an
  alpha Tink dependency for the same primitive.
- **iOS** — the `WeftBiometricsKit` façade writes generic-password items with the store name as
  `kSecAttrService`, the app key as `kSecAttrAccount`, and
  `kSecAttrAccessibleWhenUnlockedThisDeviceOnly` so a value never leaves the device in a backup and
  cannot be read while the device is locked. A locked Keychain reports `StorageFailure`, and
  `state()` reports `Locked`.
- **Desktop** — the app supplies a `SecureStore` through `desktopBiometricsPlugin(secureStore)`. The
  default `InMemorySecureStore` reports `isPersistent = false`; it is for previews, tests, and a
  Desktop build that keeps nothing sensitive.
- **Web** — `SecureStoreState.Unsupported`, and every write fails with `Unsupported`. Returning an
  empty value would let an app read "no secret" instead of "no store".

The store is not biometric-bound in this version. A prompt proves user presence; the store protects
values behind the device unlock and the platform keystore. Binding an item to a prompt — Android's
`BiometricPrompt.CryptoObject` with a `setUserAuthenticationRequired` key, Apple's
`SecAccessControl(.biometryCurrentSet)` — is the next milestone. Until it ships, this documentation
and the module's `AGENTS.md` must not claim it.

## Startup and lifecycle

Android builds the Weft graph before an Activity exists, and `BiometricPrompt` needs a
`FragmentActivity`:

```kotlin
initializeWeftBiometrics(applicationContext)          // startup, before the first use

class VaultActivity : FragmentActivity() {            // a screen that prompts
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        attachWeftBiometricsActivity(this)
    }

    override fun onDestroy() {
        detachWeftBiometricsActivity(this)
        super.onDestroy()
    }
}
```

The runtime holds the Activity weakly. Without it, `authenticate` returns
`Failed(NotConfigured)` while `capability()` and the store keep working. Apple needs no startup call;
the app's Info.plist must carry `NSFaceIDUsageDescription`, and the module does not prompt for
permission on its own.

## Application rules

- A successful prompt is presence, not authorization. The app's own policy decides what an unlocked
  vault allows, and a server call still needs its own credential.
- Do not prompt on every screen: the platform throttles repeated failures, and a locked-out sensor
  reports `LockedOut` until the device credential unlocks it.
- Do not store the app's passwords, tokens, or private keys anywhere except the secure store, and
  never in `SharedPreferences`, `NSUserDefaults`, or a browser storage API.
- Desktop and Web must stay honest: authentication reports `Unsupported`, and a caller that needs
  presence on those targets uses the host's own facility.
- A target without a store fails every operation, including `get`, `remove`, and `clear`, instead of
  answering "nothing stored". A read that silently returned `null` would look like a signed-out
  user to `weft-login`, so the app decides what to show.

### Keeping Weft login data here

`weft-login` ships its own stores and does not depend on this module. An app that wants one secure
store for both signs in through `weft-login` and gives it a `StatefulLoginStorage` over
`SecureStore` (prefix the keys, treat an empty value as absent, map `SecureStoreState` to
`LoginStorageAvailability`, and wrap `BiometricException` into `LoginException` because
`BiometricFailureReason.StorageFailure` covers a locked and a failed store alike). Moving an
existing session there uses `StatefulLoginPlugin.migrateStorage`, which reads the copy back before
it lets the old store go. See [Supabase login with Weft](login.md#storage-lifetime-lock-and-migration).
`SecureStoreLoginKeyTest` fixes the key and payload contract the two modules share.

## Verification

```bash
./gradlew :weft-biometrics:jvmTest :weft-biometrics:compileKotlinWasmJs
./gradlew :weft-biometrics:compileKotlinAndroid
./gradlew :weft-biometrics:linkDebugFrameworkIosArm64
swift test --package-path weft-biometrics/iosInterop/WeftBiometricsKit
```

No test writes to a real Keychain or an Android Keystore. A live prompt needs an enrolled biometric
on a device, and a Keychain round trip needs a signed app; both remain release gates.
