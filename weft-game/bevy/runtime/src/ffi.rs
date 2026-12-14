//! JNI entry points. Symbols are named after `run.thespot.weft.game.bevy.BevyNative` in Kotlin.
//!
//! Everything here is called from the UI thread (surface callbacks, Compose button handlers).
//! The Bevy loop runs on its own thread; Kotlin → Rust is a queue, Rust → Kotlin is a
//! `GlobalRef` call that Kotlin bounces to the main looper.

use std::ffi::c_void;
use std::sync::Mutex;
use std::sync::atomic::Ordering;

use jni::JNIEnv;
use jni::objects::{JObject, JString};
use jni::sys::{jboolean, jfloat, jint, jlong, jstring};

use crate::app_view::AndroidSurface;
use crate::scene::RuntimeControl;
use crate::{asset_io, bridge, bridge_android, scene};

struct Session {
    thread: std::thread::JoinHandle<()>,
    control: RuntimeControl,
}

static SESSION: Mutex<Option<Session>> = Mutex::new(None);

/// Stops the loop, waits for the thread (which drops the Bevy world and therefore the
/// `ANativeWindow` reference) and forgets the session.
fn teardown(wait: bool) {
    let Ok(mut slot) = SESSION.lock() else { return };
    if let Some(session) = slot.take() {
        session.control.request_stop();
        if wait {
            let _ = session.thread.join();
        }
    }
}

fn control() -> Option<RuntimeControl> {
    SESSION.lock().ok().and_then(|slot| slot.as_ref().map(|session| session.control.clone()))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativePrepare(
    mut env: JNIEnv,
    _this: JObject,
    asset_manager: JObject,
) -> jboolean {
    bridge_android::install_vm(&mut env);
    let manager = unsafe { ndk_sys::AAssetManager_fromJava(env.get_raw(), asset_manager.as_raw()) };
    asset_io::install(manager);
    u8::from(!manager.is_null()) as jboolean
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeCreate(
    mut env: JNIEnv,
    _this: JObject,
    surface: JObject,
    width: jint,
    height: jint,
    density: jfloat,
    config: JString,
    callback: JObject,
) -> jlong {
    // A previous surface must be fully gone before the new one is handed to the renderer.
    teardown(true);

    let native_window = unsafe { ndk_sys::ANativeWindow_fromSurface(env.get_raw(), surface.as_raw()) };
    let Some(surface) = AndroidSurface::from_raw(native_window as *mut c_void) else {
        bridge::error("ANativeWindow_fromSurface returned null");
        return 0;
    };

    let config_text = env
        .get_string(&config)
        .map(|value| value.to_string_lossy().into_owned())
        .unwrap_or_default();
    let config = scene::parse_config(&config_text);

    if !bridge_android::install_callback(&mut env, &callback) {
        bridge::error("could not keep a reference to the Kotlin callback");
    }

    let control = RuntimeControl::new();
    let thread_control = control.clone();
    let width = width.max(1) as u32;
    let height = height.max(1) as u32;
    let density = if density > 0.0 { density } else { 1.0 };

    let spawned = std::thread::Builder::new().name("weft-bevy".to_string()).spawn(move || {
        let outcome = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
            let mut app = scene::build_app(surface, width, height, density, config, thread_control);
            let _ = app.run();
        }));
        if outcome.is_err() {
            bridge::error("bevy runtime panicked (see logcat: adb logcat -s bevy_bevy_runtime)");
        }
        bridge_android::detach_current_thread();
    });

    match spawned {
        Ok(thread) => {
            if let Ok(mut slot) = SESSION.lock() {
                *slot = Some(Session { thread, control });
            }
            1
        }
        Err(error) => {
            bridge::error(&format!("could not start the render thread: {error}"));
            0
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeSurfaceChanged(
    _env: JNIEnv,
    _this: JObject,
    width: jint,
    height: jint,
) {
    if let Some(control) = control() {
        control.resize(width.max(1) as u32, height.max(1) as u32);
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeSurfaceDestroyed(_env: JNIEnv, _this: JObject) {
    teardown(true);
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativePause(_env: JNIEnv, _this: JObject) {
    if let Some(control) = control() {
        control.pause(true);
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeResume(_env: JNIEnv, _this: JObject) {
    if let Some(control) = control() {
        control.pause(false);
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeSend(
    mut env: JNIEnv,
    _this: JObject,
    target: JString,
    method: JString,
    payload: JString,
) {
    let target_text = env.get_string(&target).map(|value| value.to_string_lossy().into_owned()).unwrap_or_default();
    let method_text = env.get_string(&method).map(|value| value.to_string_lossy().into_owned()).unwrap_or_default();
    let payload_text = env.get_string(&payload).map(|value| value.to_string_lossy().into_owned()).unwrap_or_default();
    bridge::push_command(target_text, method_text, payload_text);
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeDestroy(_env: JNIEnv, _this: JObject) {
    teardown(true);
    bridge_android::clear_callback();
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeIsRunning(_env: JNIEnv, _this: JObject) -> jboolean {
    match SESSION.lock() {
        Ok(slot) => u8::from(slot.as_ref().is_some_and(|session| !session.control.stop.load(Ordering::SeqCst))) as jboolean,
        Err(_) => 0,
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_run_thespot_weft_game_bevy_BevyNative_nativeVersion(env: JNIEnv, _this: JObject) -> jstring {
    match env.new_string(crate::VERSION) {
        Ok(value) => value.into_raw(),
        Err(_) => JObject::null().into_raw(),
    }
}
