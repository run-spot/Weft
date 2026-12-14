//! C entry points for iOS. Kotlin binds them through `runtime/weft_bevy_ios.def` and calls them from
//! the surface it creates; the symbol names are the contract, so `BevyIosNative` in `iosMain` lists
//! them a second time and both files change together.
//!
//! Every function is called from the main thread (view creation, layout, background/foreground
//! notifications, HUD buttons). The Bevy loop runs on its own thread: Kotlin → Rust is the queue in
//! [`crate::bridge`], Rust → Kotlin is the callback registered here.

use std::ffi::{CStr, CString, c_char, c_void};
use std::sync::atomic::Ordering;
use std::sync::{Mutex, OnceLock};

use crate::app_view_ios::IosSurface;
use crate::bridge_ios::{self, Callback};
use crate::scene::{self, RuntimeControl};

struct Session {
    thread: std::thread::JoinHandle<()>,
    control: RuntimeControl,
}

static SESSION: Mutex<Option<Session>> = Mutex::new(None);

/// Stops the loop, waits for the thread (which drops the Bevy world, and with it the Metal surface)
/// and forgets the session.
fn teardown() {
    let Ok(mut slot) = SESSION.lock() else { return };
    if let Some(session) = slot.take() {
        session.control.request_stop();
        let _ = session.thread.join();
    }
}

fn control() -> Option<RuntimeControl> {
    SESSION.lock().ok().and_then(|slot| slot.as_ref().map(|session| session.control.clone()))
}

/// Reads a borrowed C string; a null pointer becomes an empty string.
///
/// # Safety
///
/// `text` must be null or point at a NUL-terminated string that stays valid for the call.
unsafe fn borrowed(text: *const c_char) -> String {
    if text.is_null() {
        return String::new();
    }
    unsafe { CStr::from_ptr(text) }.to_string_lossy().into_owned()
}

/// ABI version of the C surface, for a caller that wants to check the library it linked.
#[unsafe(no_mangle)]
pub extern "C" fn weft_bevy_ios_abi_version() -> u32 {
    1
}

/// Takes the view, builds the world from `config_json`, and starts the loop on its own thread.
///
/// `ui_view` is an `MTKView*` (a `UIView` whose layer is a `CAMetalLayer`), `width`/`height` are the
/// surface size in physical pixels and `scale` is the screen scale factor. Returns `1` when the loop
/// started and `0` when it refused, in which case the error was already reported through `callback`.
///
/// # Safety
///
/// `ui_view` must be a live `UIView*` that outlives the loop (Kotlin owns it), and `config_json` must
/// be null or a NUL-terminated string.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn weft_bevy_ios_create(
    ui_view: *mut c_void,
    width: f64,
    height: f64,
    scale: f64,
    config_json: *const c_char,
    callback: Option<Callback>,
) -> i32 {
    // A previous surface must be fully gone before the new view is handed to the renderer.
    teardown();
    bridge_ios::install(callback);

    let Some(surface) = IosSurface::from_view(ui_view) else {
        crate::bridge::error("the host passed no UIView to the Bevy runtime");
        return 0;
    };

    let config = scene::parse_config(&unsafe { borrowed(config_json) });
    let control = RuntimeControl::new();
    let thread_control = control.clone();
    let width = width.max(1.0) as u32;
    let height = height.max(1.0) as u32;
    let density = if scale > 0.0 { scale as f32 } else { 1.0 };

    let spawned = std::thread::Builder::new().name("weft-bevy".to_string()).spawn(move || {
        let outcome = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
            let mut app = scene::build_app(surface, width, height, density, config, thread_control);
            let _ = app.run();
        }));
        if outcome.is_err() {
            crate::bridge::error("bevy runtime panicked (see the Xcode console for the Rust backtrace)");
        }
    });

    match spawned {
        Ok(thread) => {
            if let Ok(mut slot) = SESSION.lock() {
                *slot = Some(Session { thread, control });
            }
            1
        }
        Err(error) => {
            crate::bridge::error(&format!("could not start the render thread: {error}"));
            0
        }
    }
}

/// Reports the new surface size in physical pixels; the loop applies it on its next frame.
#[unsafe(no_mangle)]
pub extern "C" fn weft_bevy_ios_resize(width: f64, height: f64) {
    if let Some(control) = control() {
        control.resize(width.max(1.0) as u32, height.max(1.0) as u32);
    }
}

/// Stops frame consumption while keeping the world.
#[unsafe(no_mangle)]
pub extern "C" fn weft_bevy_ios_pause() {
    if let Some(control) = control() {
        control.pause(true);
    }
}

/// Continues a paused loop.
#[unsafe(no_mangle)]
pub extern "C" fn weft_bevy_ios_resume() {
    if let Some(control) = control() {
        control.pause(false);
    }
}

/// Queues one game message; the schedule drains the queue once per frame.
///
/// # Safety
///
/// Every argument must be null or a NUL-terminated string valid for the call.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn weft_bevy_ios_send(target: *const c_char, method: *const c_char, payload: *const c_char) {
    let target = unsafe { borrowed(target) };
    let method = unsafe { borrowed(method) };
    let payload = unsafe { borrowed(payload) };
    crate::bridge::push_command(target, method, payload);
}

/// Stops the loop and joins its thread. Kotlin calls it before it drops the view, so the Metal layer
/// is never presented into after UIKit released it.
#[unsafe(no_mangle)]
pub extern "C" fn weft_bevy_ios_destroy() {
    teardown();
    bridge_ios::install(None);
}

/// `1` while a loop is running or paused on this process.
#[unsafe(no_mangle)]
pub extern "C" fn weft_bevy_ios_is_running() -> i32 {
    match SESSION.lock() {
        Ok(slot) => i32::from(slot.as_ref().is_some_and(|session| !session.control.stop.load(Ordering::SeqCst))),
        Err(_) => 0,
    }
}

/// Version the runtime was built with, for diagnostics. The pointer is owned by this library and
/// stays valid for the life of the process.
#[unsafe(no_mangle)]
pub extern "C" fn weft_bevy_ios_version() -> *const c_char {
    static VERSION: OnceLock<CString> = OnceLock::new();
    VERSION
        .get_or_init(|| CString::new(crate::VERSION).unwrap_or_default())
        .as_ptr()
}
