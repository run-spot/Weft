# `:weft-game:bevy` Library

## Role

`weft-game-bevy` is the Bevy implementation of the shared `WeftGameEngine` capability defined in
`:weft-core`. It publishes as `run.thespot.weft:weft-game-bevy` and is version-aligned by
`:weft-bom`. It targets Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (`jvm`), and the
browser (`wasmJs`).

The artifact ships no engine binary, the same rule the Unity leaf follows. Bevy renders through wgpu
into a native window, so the mobile source sets own the surface and hand the native half a raw window
handle: Android drives a `SurfaceView` and passes an `ANativeWindow`, iOS hosts an `MTKView` and
passes its `UIView`, whose layer is a `CAMetalLayer`. That native half is the Rust crate in
`runtime/`, which the app cross-compiles and packages as `libweft_bevy_runtime.so` (Android) or
`weft_bevy_runtime.xcframework` (iOS). Kotlin side and Rust side are versioned together but built
apart: the leaf's `check`, publication metadata, and every non-mobile target work with no Rust
toolchain on the machine. Desktop and the browser have no runtime here and report
`WeftGameState.Unsupported`, so a shared composition root compiles and publishes everywhere.

## Entry points

- `BevyGame.kt` exposes the `BevyGame` plugin, its `BevyGameConfig`, and the engine that creates
  controllers and renders `BevyGamePlatformSurface`.
- `BevyGameConfig.kt` holds the scene settings the native side reads once per surface
  (`autoPauseOnBackground`, `initialSpeed`, `initialColor`) plus the pure functions
  `buildSceneConfigJson`, `normalizeSceneSpeed`, and `normalizeSceneColor` that a test reads.
- `BevyRuntime.kt` is the Android-only process view the contract does not cover: `frameStats`,
  `engineVersion`, and `loadError` as `StateFlow`s, so a HUD can show FPS and an app can explain a
  missing `.so` without parsing a message.
- `BevyGamePlatform.kt` is the common boundary: `expect` surface and `expect` initial state, with
  Android, iOS, JVM, and Wasm actuals beside it, and `bevyUnsupportedReason` for the two targets
  without a runtime.
- `BevyNative.kt` (Android) is the JNI surface of `libweft_bevy_runtime.so` - `nativePrepare`,
  `nativeCreate`, `nativeSurfaceChanged`, `nativeSurfaceDestroyed`, `nativePause`, `nativeResume`,
  `nativeSend`, `nativeDestroy`, `nativeIsRunning`, `nativeVersion` - plus `BevyNativeCallback`, the
  reverse channel that hops every report to the main looper.
- `BevyGameBridge.kt` (Android) implements `WeftGameBridge` over those entry points.
- `BevyGamePlatform.android.kt` owns the `SurfaceView`, the three holder transitions, the host
  lifecycle, and the release path.
- `BevyIosBindings.kt` (iOS) is the C surface of the same crate: an `expect` object whose actuals
  call the cinterop bindings from `runtime/include/weft_bevy_ios.h` and `runtime/weft_bevy_ios.def`
  (`weft_bevy_ios_create`, `_resize`, `_pause`, `_resume`, `_send`, `_destroy`, `_is_running`,
  `_version`). The actuals live in `src/iosArm64Main` and `src/iosSimulatorArm64Main` because a
  cinterop klib is per target and invisible to the metadata compilation of a shared source set.
- `BevyIosHost.kt` (iOS) owns the `MTKView`, the first-size start, the app lifecycle, the release
  path, and `BevyIosReports`, the single main-queue hop the C callback reports through.
- `BevyGameBridge.ios.kt` (iOS) implements `WeftGameBridge` over the C entry points.
- `BevyGamePlatform.ios.kt` hosts the `MTKView` in `UIKitView` and forwards the Compose size.
- `runtime/` is the Rust crate (`weft_bevy_runtime`): `src/scene.rs` builds the Bevy app and the
  rotating-cube scene, `src/bridge.rs` holds the command queue and the platform-neutral sink,
  `src/ffi.rs` exports the JNI symbols, `src/ffi_ios.rs` the C symbols, `src/app_view.rs` wraps the
  `ANativeWindow`, `src/app_view_ios.rs` borrows the `UIView`, and the two `asset_io*` modules read
  packaged assets from an `AAssetManager` and from the app bundle.
- `runtime/scripts/build-android.sh` cross-compiles for `arm64-v8a`, strips the `.so`, and exits 0
  with a `SKIP` line when the toolchain is absent.
- `runtime/scripts/build-ios.sh` builds both iOS slices into one xcframework and exits 0 with a
  `SKIP` line when it is not on macOS or the Rust targets or Xcode are missing.
- `koin/BevyGameWeftContribution.kt` installs the engine for apps that collect `WeftContribution`.

## Dependencies

- Depends on: `:weft-core` for `WeftGameEngine`, the controller, state, message, and bridge
  contracts; Koin annotations for the contribution; `lifecycle-runtime-compose` on Android for
  `LocalLifecycleOwner`.
- Depended on by: applications that select Bevy as their game engine. Never depend on another engine
  leaf or on an app's engine binary.
- Hierarchy: this leaf sits under [the game namespace guide](../AGENTS.md) and the
  [repository guide](../../AGENTS.md).

## Rules

- Never commit a built `.so`, an APK, or a Rust `target/` directory: `runtime/` holds source only and
  `buildBevyRust` writes to `build/rust/jniLibs`.
- Keep the JNI symbol names in `runtime/src/ffi.rs` in step with `BevyNative`: a renamed Kotlin class
  or a `internal` module changes the JVM name and `System.loadLibrary` then fails at runtime, not at
  build time.
- Keep `runtime/include/weft_bevy_ios.h`, `runtime/weft_bevy_ios.def`, and the two `BevyIosBindings`
  actuals in step. cinterop turns a header change into a compile error, so a new function is four
  edits in one commit, not two - and the two actuals stay identical because the header is the only
  source of truth.
- Android and iOS are the only targets with a runtime. A new target needs a real surface and a wgpu
  backend, not a placeholder that pretends to run the engine.
- The engine reports `WeftGameState.Error` when the app shipped no library; never draw an empty
  surface in its place.
- Keep the frame counters on `BevyRuntime` instead of the controller's message channel: a tick per
  half second would flood a HUD-facing flow with records no screen needs.

## Verification

- `./gradlew :weft-game:bevy:check`
- `./gradlew :weft-game:bevy:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-game:bevy:checkPomFileForAndroidPublication`
- `./gradlew :weft-game:bevy:checkPomFileForJvmPublication`
- `./gradlew :weft-game:bevy:checkPomFileForWasmJsPublication`
- `./gradlew :weft-game:bevy:compileKotlinIosArm64 :weft-game:bevy:compileKotlinIosSimulatorArm64`
- `./gradlew :weft-game:bevy:buildBevyRust` - needs Rust, `cargo-ndk`, and an Android NDK;
  `-PweftBevyRustRelease=true` builds the stripped release library.
- `./gradlew :weft-game:bevy:buildBevyRustIos` - needs macOS, Xcode, and the two
  `aarch64-apple-ios*` Rust targets; writes `build/rust/ios/weft_bevy_runtime.xcframework`.
- `./gradlew :weft-game:bevy:compileKotlinIosArm64` also runs the cinterop, so it proves the header
  and the Kotlin bindings agree without a device.
- `./gradlew verifyWeftGameLayout` - namespace layout and leaf registration.
