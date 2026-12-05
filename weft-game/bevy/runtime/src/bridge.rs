//! The Kotlin ↔ Rust bridge.
//!
//! Kotlin → Rust goes through a queue (`nativeSend`) that the Bevy schedule drains once per
//! frame, so no JNI call ever happens on the render loop's critical path.
//! Rust → Kotlin calls the `BevyNativeCallback` object that was handed over in `nativeCreate`.
//! Those calls can come from the render thread, so the thread is attached to the JVM first
//! (`attach_current_thread_permanently`); Kotlin hops to the main looper before touching Compose.

use std::sync::{Mutex, OnceLock};

use jni::objects::{GlobalRef, JObject, JValue};
use jni::{JNIEnv, JavaVM};

static JAVA_VM: OnceLock<JavaVM> = OnceLock::new();
static CALLBACK: Mutex<Option<GlobalRef>> = Mutex::new(None);
static COMMANDS: Mutex<Vec<Command>> = Mutex::new(Vec::new());

#[derive(Clone, Debug)]
pub struct Command {
    pub target: String,
    pub method: String,
    pub payload: String,
}

pub fn install_vm(env: &mut JNIEnv) -> bool {
    match env.get_java_vm() {
        Ok(vm) => {
            let _ = JAVA_VM.set(vm);
            true
        }
        Err(_) => false,
    }
}

pub fn install_callback(env: &mut JNIEnv, callback: &JObject) -> bool {
    match env.new_global_ref(callback) {
        Ok(reference) => {
            if let Ok(mut slot) = CALLBACK.lock() {
                *slot = Some(reference);
            }
            true
        }
        Err(_) => false,
    }
}

pub fn clear_callback() {
    if let Ok(mut slot) = CALLBACK.lock() {
        *slot = None;
    }
}

fn with_callback(action: impl FnOnce(&mut JNIEnv, &GlobalRef)) {
    let Some(vm) = JAVA_VM.get() else { return };
    let Ok(slot) = CALLBACK.lock() else { return };
    let Some(callback) = slot.as_ref() else { return };
    let Ok(mut env) = vm.attach_current_thread_permanently() else { return };
    action(&mut env, callback);
    if env.exception_check().unwrap_or(false) {
        let _ = env.exception_describe();
        let _ = env.exception_clear();
    }
}

/// First frame is on screen.
pub fn ready() {
    with_callback(|env, callback| {
        let _ = env.call_method(callback, "onReady", "()V", &[]);
    });
}

/// A frame statistics tick (called a few times per second, not every frame).
pub fn frame(fps: f32, frame_count: i64) {
    with_callback(|env, callback| {
        let _ = env.call_method(callback, "onFrame", "(FJ)V", &[JValue::Float(fps), JValue::Long(frame_count)]);
    });
}

/// An engine-level message for the host (e.g. echo of a scene command).
pub fn message(target: &str, method: &str, payload: &str) {
    with_callback(|env, callback| {
        let (Ok(target), Ok(method), Ok(payload)) = (env.new_string(target), env.new_string(method), env.new_string(payload)) else {
            return;
        };
        let _ = env.call_method(
            callback,
            "onMessage",
            "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V",
            &[
                JValue::Object(target.as_ref()),
                JValue::Object(method.as_ref()),
                JValue::Object(payload.as_ref()),
            ],
        );
    });
}

pub fn error(message: &str) {
    with_callback(|env, callback| {
        let Ok(payload) = env.new_string(message) else { return };
        let _ = env.call_method(callback, "onError", "(Ljava/lang/String;)V", &[JValue::Object(payload.as_ref())]);
    });
}

pub fn push_command(target: String, method: String, payload: String) {
    if let Ok(mut queue) = COMMANDS.lock() {
        queue.push(Command { target, method, payload });
    }
}

/// Detaches the loop thread from the JVM when it is about to die.
pub fn detach_current_thread() {
    if let Some(vm) = JAVA_VM.get() {
        unsafe { vm.detach_current_thread() };
    }
}

/// Takes everything Kotlin sent since the last frame.
pub fn drain_commands() -> Vec<Command> {
    match COMMANDS.lock() {
        Ok(mut queue) => std::mem::take(&mut *queue),
        Err(_) => Vec::new(),
    }
}
