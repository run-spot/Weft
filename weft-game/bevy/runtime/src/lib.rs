//! `weft_bevy_runtime` — a Bevy app embedded inside a host view owned by Kotlin.
//!
//! Two hosts exist and both keep winit out of the build: Android hands over an `ANativeWindow`
//! taken from a `SurfaceView`, iOS hands over the `UIView` of an `MTKView`, whose layer is a
//! `CAMetalLayer`. In both cases we drive Bevy with `ScheduleRunnerPlugin` on our own thread, queue
//! the messages Kotlin sends, and report readiness, frame statistics, game messages and errors back
//! through the platform's reverse channel: a JNI callback on Android, a C function pointer on iOS.
//!
//! `weft-game/bevy/AGENTS.md` and `docs/architecture/games.md` describe how the Kotlin leaf loads
//! this library and how an app packages the built `.so` (Android) or `.xcframework` (iOS).

mod bridge;

#[cfg(target_os = "android")]
mod bridge_android;
#[cfg(target_os = "ios")]
mod bridge_ios;

#[cfg(target_os = "android")]
mod app_view;
#[cfg(target_os = "ios")]
mod app_view_ios;

#[cfg(target_os = "android")]
mod asset_io;
#[cfg(target_os = "ios")]
mod asset_io_ios;

#[cfg(any(target_os = "android", target_os = "ios"))]
mod scene;

#[cfg(target_os = "android")]
mod ffi;
#[cfg(target_os = "ios")]
mod ffi_ios;

/// Bumped whenever the ABI changes in a way Kotlin must know about. The scene, the command names,
/// and the reverse-channel shape are the same on both hosts.
pub const VERSION: &str = "0.2.0";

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
#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
pub fn android_main(_app: android_activity::AndroidApp) {}
