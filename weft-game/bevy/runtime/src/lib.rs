//! `weft_bevy_runtime` — a Bevy app embedded inside an Android `SurfaceView`.
//!
//! It is the native half of `:weft-game:bevy`. winit is not part of the feature set: the Kotlin
//! side owns the surface, hands us the `ANativeWindow` and we drive Bevy with
//! `ScheduleRunnerPlugin` on our own thread. Messages from Kotlin are queued and drained once per
//! frame; FPS, readiness, errors and game messages travel back through a JNI callback.
//!
//! `weft-game/bevy/AGENTS.md` and `docs/architecture/games.md` describe how the Kotlin leaf loads
//! this library and how an app packages the built `.so`.

mod app_view;
mod asset_io;
mod bridge;
mod ffi;
mod scene;

/// Bumped whenever the JNI surface changes in a way Kotlin must know about.
pub const VERSION: &str = "0.1.0";

/// Also exported for `nm`-style sanity checks after a build.
#[unsafe(no_mangle)]
pub extern "system" fn weft_bevy_abi_version() -> u32 {
    1
}

/// Never called. `bevy_asset` depends on `bevy_android` → `android-activity` on Android, and that
/// crate's native-activity glue references `android_main` as an *undefined* symbol. Android's
/// linker resolves shared libraries with `RTLD_NOW`, so leaving it undefined makes
/// `System.loadLibrary` fail with "cannot locate symbol android_main". Our host is a plain
/// `Activity` (the glue's `ANativeActivity_onCreate` is never invoked), so an empty body is enough
/// — and it is the honest statement that we do not use the NativeActivity entry point.
#[unsafe(no_mangle)]
pub fn android_main(_app: android_activity::AndroidApp) {}
