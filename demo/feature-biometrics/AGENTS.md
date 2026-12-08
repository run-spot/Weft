# feature-biometrics - the biometrics capability tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-biometrics` module only.

## Role

This module demonstrates `weft-biometrics`: the capability the platform reports, the platform prompt
with copy the user types on the page, the platform secure store driven key by key, and one
app-owned vault that only a confirmed match unlocks. The plugin is installed in the app runtime, so
the page reads it from `LocalWeft` and treats `not installed` as a normal state.

## Entry points

- `BiometricsDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 81`, badge `BIO`.
- `BiometricsDemoScreen` - capability, prompt, secure store, vault lock, event log.
- `BiometricsDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` (which owns `DemoVaultLock`) and `run.thespot.weft:weft-biometrics`. The
Android app calls `initializeWeftBiometrics(this)` at startup and
`attachWeftBiometricsActivity(this)`/`detachWeftBiometricsActivity(this)` around the visible
lifetime; `MainActivity` is a `FragmentActivity` because the prompt requires one. iOS needs only
`NSFaceIDUsageDescription` in `Info.plist`.

## Rules

- Never treat a prompt as authorization. A match proves presence; the vault is the app's policy and
  every non-success outcome leaves it locked.
- Never claim the store is biometrically bound: values are protected at rest behind the device
  unlock, and the page says so.
- Read the library's state, do not invent copy for it: a platform's `NotEnrolled`, `NoHardware`,
  `LockedOut` or `NotConfigured` is shown as it is.
- Keep the values the page writes obviously fake; a real app never puts a real secret in a demo
  screen.
- Keep the `@Preview`; it renders with no plugin installed, which is the honest empty state.

## Verification

```sh
./gradlew -p demo :feature-biometrics:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
./gradlew -p demo :composeApp:compileKotlinIosSimulatorArm64
./gradlew -p demo :iosApp:linkDebugExecutableIosSimulatorArm64
```
