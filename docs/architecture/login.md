# Supabase login with Weft

`:weft-login` provides a Supabase Auth implementation for native OAuth sign-in with Authorization Code and PKCE. It stores sessions and pending PKCE data in Android Keystore-backed encrypted storage or the iOS Keychain. The Supabase URL and publishable key are public client configuration; never place a Supabase secret or `service_role` key in an app.

The Android adapter also supports Restore Credentials, sometimes described as zero-tap sign-in. On a new device it asks Credential Manager for the app's transferred restore key, sends the assertion to Supabase Auth, and stores the new session. This is an Android-only capability; iOS uses the shared OAuth and session APIs.

## Configure the capability

Add `weft-login` and install its plugin through `Weft`:

~~~kotlin
val weft = Weft {
    install(WeftLogin) {
        supabaseUrl = "https://your-project.supabase.co"
        publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        redirectUri = "com.example.app://auth/callback"
    }
}

val login = weft.get<LoginPlugin>()
~~~

For a multi-module app using Koin, `weft-login` publishes a discovered contribution so the app
does not need to repeat `install(WeftLogin)`. Set the public values `weft.login.supabaseUrl`,
`weft.login.publishableKey`, and `weft.login.redirectUri` in Koin properties. The publishable key
is intended for client use; never put a Supabase secret or `service_role` key there. See the
[shared contribution assembly](library-modules.md#plugin-installation-model).

Register the exact app callback URL in Supabase Auth's URL configuration. Configure the identity provider in the Supabase Dashboard and use the Supabase project's provider callback URL at the identity provider. Keep provider client secrets in Supabase's trusted configuration; the app only needs its public Supabase key.

## OAuth with PKCE

Initialize with the platform storage helper, open the returned URL in the system browser, and pass the matching app callback back to the plugin:

~~~kotlin
// Android
login.initialize(activity)
val request = login.beginOAuthSignIn(provider = "google")
request.openInSystemBrowser(activity)

// In the app's deep-link handler
val session = login.completeOAuthSignIn(callbackUri.toString())
~~~

On iOS, call `login.initialize()` and `request.openInSystemBrowser()`, then route the registered URL to `completeOAuthSignIn`. The app owns its URL scheme or universal-link configuration and the lifecycle hook that receives the callback.

The plugin creates a fresh PKCE verifier for each attempt and validates the callback URL before exchanging the one-use authorization code. Supabase Auth owns and validates the OAuth provider `state`; its native PKCE callback returns the authorization `code` to the app. `LoginPlugin.session` exposes the current in-memory session; call `refreshSession()` when the app needs to renew it.

## Android Restore Credentials

Restore Credentials require Android 9 (API 28), Credential Manager 1.5.0 or later, and compatible Google Play services. Devices without a supported provider should continue through the normal OAuth sign-in path. The adapter returns `null` when no restore credential exists; provider and Supabase errors remain `LoginException`s for the app to handle.

Call restore before showing the sign-in screen when no local session was loaded. After a successful sign-in, create the restore credential once. Use the Activity context for Credential Manager calls:

~~~kotlin
val session = login.initialize(activity)
    ?: login.restoreWithCredential(activity)

if (session != null && login.isRestoreCredentialSupported()) {
    login.createRestoreCredential(activity)
}
~~~

Clear both the Android restore key and the Supabase session when the user signs out:

~~~kotlin
login.signOut(activity)
~~~

`AndroidLoginStorage` uses Android Keystore with AES-GCM and stores its ciphertext under `noBackupFilesDir`. Restore Credentials transfer is handled by Google Play services independently of that app-private session file. `IosLoginStorage` uses the iOS Keychain. Neither store deletes its data when a read fails; see [Storage lifetime, lock, and migration](#storage-lifetime-lock-and-migration).

### Supabase project setup

Supabase Passkey Auth is currently experimental. Enable it in the project's Authentication → Passkeys settings and choose a stable relying-party ID before users enroll credentials. Changing the ID makes existing credentials unusable. Add the Android signing certificate origin in the form `android:apk-key-hash:<base64url SHA-256 certificate hash>` to the allowed origins and configure the Android Digital Asset Links association for the relying-party domain.

Weft registers the Android restore key as a Supabase passkey named `Android restore key`. The current Supabase API does not provide a distinct restore-key type, so it appears in the same passkey inventory as user-created passkeys. The implementation uses Supabase's experimental passkey options, registration, authentication, and deletion endpoints; review provider changes before upgrading or releasing it.

Restore-key creation uses cloud backup when end-to-end encrypted backup is available and retries as device-to-device-only when Android reports that cloud E2EE is unavailable. The key must be cleared locally on sign-out because Credential Manager does not remove it automatically.

## Storage lifetime, lock, and migration

### Availability instead of "signed out"

A store that cannot be read right now is not an empty store. A locked device, a Keychain that
denies access while the screen is locked, and an Android Keystore key that was invalidated by a
credentials reset all mean the stored session may still be there. `LoginStorage` cannot express
that, so the platform stores implement `StatefulLoginStorage`:

~~~kotlin
val session = login.initialize(activity)
if (session == null) {
    when ((login as? StatefulLoginPlugin)?.storageAvailability?.value) {
        LoginStorageAvailability.Locked -> showUnlockAndRetry()
        LoginStorageAvailability.Unsupported -> showSignInWithoutPersistence()
        else -> showSignIn()
    }
}
~~~

`LoginStorageAvailability` has three values: `Available`, `Locked`, and `Unsupported`. A corrupt
store is reported as `Locked` because the public enum has no separate value; the module keeps the
distinction internally. Availability is also readable as `StatefulLoginPlugin.storageAvailability`
after `initialize`.

The lookup is a cast, not a registry type: `Weft` registers one plugin under `LoginPlugin::class`, so
`weft.getOrNull<StatefulLoginPlugin>()` always returns `null` while
`weft.get<LoginPlugin>() as? StatefulLoginPlugin` returns the Supabase implementation.

### Behavior changes

1. `initialize` returns `null` and reports `Locked` or `Unsupported` instead of throwing when the
   store cannot be read. A stored session that is there but undecodable still raises its own
   `LoginException` (`invalid_response` or `session_invalid`) and is not reported as a storage
   failure.
2. The Android store no longer deletes its file when decryption fails. Writes are refused with
   `LoginException("storage_locked")` while the store is locked, so a session that becomes readable
   after unlock is not overwritten. Corruption and an invalidated key still allow a fresh sign-in to
   replace the unreadable data.
3. iOS write failures raise `LoginException("storage_failure")`, or `"storage_locked"` when the
   Keychain answers `errSecInteractionNotAllowed`, instead of `IllegalStateException`.
4. `refreshSession` reports a locked store as `LoginException("storage_locked")` and keeps the
   in-memory session; `signOut` wraps a storage failure as `"storage_failure"` and still clears the
   in-memory session.

### Migration (G6)

The app-owned secure store from `weft-biometrics` keeps values under a different Keychain service,
so adopting it means moving the four stored accounts:

| Account | Holds |
|---|---|
| `session` | the Supabase session JSON |
| `oauth.pkce.verifier` | the PKCE verifier of an in-flight sign-in |
| `android.restore.passkey.id` | the Supabase passkey id behind the Android restore key |
| `android.restore.passkey.owner` | the user that passkey belongs to |

The app cannot rebuild the old Keychain service name, because it hashes an internal namespace, so
`migrateStorage` is the only safe path:

~~~kotlin
val migrated = (login as StatefulLoginPlugin).migrateStorage(SecureStoreLoginStorage(store))
~~~

`migrateStorage` reads the four accounts, refuses a target that already holds login data
(`storage_conflict`), writes and reads the copy back, and only then removes the old accounts. A
failed write removes the keys it just wrote; a failed removal puts the old values back; either way
the binding stays on the old store. `releaseStorage()` drops the binding without touching stored
values.

### App-owned adapter

The adapter that binds `SecureStore` to `LoginStorage` belongs to the app: `weft-login` must not
depend on `weft-biometrics`, and an adapter inside the library would pull a biometrics SDK into every
consumer. It is a small `StatefulLoginStorage` over a `SecureStore` and follows these rules.

- Prefix every key (`weft.login.`) so the login values cannot collide with the app's own entries.
- Treat an empty value as absent: do not write it, and read it back as `null`.
- Decode with `decodeToString(throwOnInvalidSequence = false)` so damaged bytes surface as a session
  error instead of a coding exception that escapes the `LoginException` contract.
- Map `SecureStoreState` to availability: `Available` and `Locked` as they are, and `NotConfigured`
  and `Unsupported` to `Unsupported`.
- Wrap `BiometricException` into `LoginException`. `BiometricFailureReason.StorageFailure` covers
  both a locked and a failed store, so ask `state()` again before choosing `storage_locked` or
  `storage_failure`.
- Wrap reads too. `SecureStore` fails `get`, `remove`, and `clear` as well as `put` on a target
  without a secure store, so an unwrapped read escapes `initialize`'s handling.

The adapter is app-owned, so its tests run in the app build and not in the root `verify` task;
`SecureStoreLoginKeyTest` in `weft-biometrics` covers the shared key and payload contract both sides
rely on. `StatefulLoginStorage` has been published since `0.5.0`, so the adapter can be written
against a released artifact; the demo does not carry one yet.

## Dependency versions and references

The module uses the repository's kotlinx.coroutines 1.10.2 baseline, Ktor 3.6.2, kotlinx.serialization 1.11.0, and AndroidX Credentials 1.5.0. The Android Restore Credentials guide lists 1.5.0 as the minimum supported credentials-library version. Version baseline reviewed 2026-11-26 against the [Ktor release page](https://ktor.io/docs/releases.html), [kotlinx.coroutines releases](https://github.com/Kotlin/kotlinx.coroutines/releases), [Kotlin serialization setup](https://kotlinlang.org/docs/serialization-get-started.html), and the [Android Restore Credentials guide](https://developer.android.com/identity/sign-in/restore-credentials-implementation).

- [Supabase PKCE flow](https://supabase.com/docs/guides/auth/sessions/pkce-flow)
- [Supabase passkey authentication](https://supabase.com/docs/guides/auth/passkeys)
- [Android Restore Credentials implementation](https://developer.android.com/identity/sign-in/restore-credentials-implementation)
- [Google Play quality requirements](https://support.google.com/googleplay/android-developer/answer/17492799?hl=en)

Reviewed 2026-11-26. Supabase marks passkey support experimental; verify the endpoints, Android origin rules, and Credential Manager compatibility before production rollout.
