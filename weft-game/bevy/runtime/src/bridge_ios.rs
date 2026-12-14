//! The iOS half of the reverse channel: a C function pointer provided by Kotlin.
//!
//! Kotlin passes one `weft_bevy_ios_event_callback` when it creates the loop, built with
//! `staticCFunction`, so the pointer is valid for the life of the process. Rust calls it from the
//! render thread and Kotlin hops to the main queue before it touches the controller or Compose.
//!
//! One event carries every report because a C callback cannot carry a Kotlin type: the kind says
//! which report it is, the two numbers carry frame statistics, and up to three strings carry the
//! message fields.

use std::ffi::{CString, c_char};
use std::ptr;
use std::sync::Mutex;

use crate::bridge::{self, HostSink};

/// `void (*)(int32_t kind, float fps, int64_t frames, const char *a, const char *b, const char *c)`
pub type Callback = extern "C" fn(i32, f32, i64, *const c_char, *const c_char, *const c_char);

/// The first frame is on screen.
pub const EVENT_READY: i32 = 0;
/// A frame statistics tick; `fps` and `frames` carry the values.
pub const EVENT_FRAME: i32 = 1;
/// A game message; every string carries one field of it.
pub const EVENT_MESSAGE: i32 = 2;
/// The loop failed, or the runtime rejected a command; `a` carries the text.
pub const EVENT_ERROR: i32 = 3;

static CALLBACK: Mutex<Option<Callback>> = Mutex::new(None);

/// Replaces the callback a new surface brought. `None` stops reporting, which is what a released
/// surface wants: the loop is already stopped by then, and a late report must not reach Kotlin.
pub fn install(callback: Option<Callback>) {
    if let Ok(mut slot) = CALLBACK.lock() {
        *slot = callback;
    }
    let _ = bridge::install_sink(Box::new(CallbackSink));
}

fn callback() -> Option<Callback> {
    CALLBACK.lock().ok().and_then(|slot| *slot)
}

fn c_string(text: &str) -> CString {
    // A message with an interior NUL is not something the scene produces; the lossy fallback keeps
    // the report instead of dropping it.
    CString::new(text).unwrap_or_else(|_| CString::new(text.replace('\0', " ")).unwrap_or_default())
}

struct CallbackSink;

impl HostSink for CallbackSink {
    fn ready(&self) {
        if let Some(callback) = callback() {
            callback(EVENT_READY, 0.0, 0, ptr::null(), ptr::null(), ptr::null());
        }
    }

    fn frame(&self, frames_per_second: f32, frame_count: i64) {
        if let Some(callback) = callback() {
            callback(EVENT_FRAME, frames_per_second, frame_count, ptr::null(), ptr::null(), ptr::null());
        }
    }

    fn message(&self, target: &str, method: &str, payload: &str) {
        let Some(callback) = callback() else { return };
        let target = c_string(target);
        let method = c_string(method);
        let payload = c_string(payload);
        callback(EVENT_MESSAGE, 0.0, 0, target.as_ptr(), method.as_ptr(), payload.as_ptr());
    }

    fn error(&self, message: &str) {
        let Some(callback) = callback() else { return };
        let message = c_string(message);
        callback(EVENT_ERROR, 0.0, 0, message.as_ptr(), ptr::null(), ptr::null());
    }
}

