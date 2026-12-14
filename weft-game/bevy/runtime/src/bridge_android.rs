//! The Android half of the reverse channel: a `GlobalRef` to the Kotlin `BevyNativeCallback`.
//!
//! The JNI entry points in [`crate::ffi`] install the VM and the callback; the [`JniSink`] then
//! answers [`crate::bridge`] reports by calling that object. The render thread is attached to the
//! JVM for the lifetime of the loop, and Kotlin hops to the main looper before it touches Compose.

use std::sync::Mutex;

use jni::objects::{GlobalRef, JObject, JValue};
use jni::{JNIEnv, JavaVM};

use crate::bridge::{self, HostSink};

static JAVA_VM: Mutex<Option<JavaVM>> = Mutex::new(None);
static CALLBACK: Mutex<Option<GlobalRef>> = Mutex::new(None);

/// Keeps the JVM so the render thread can attach to it.
pub fn install_vm(env: &mut JNIEnv) -> bool {
    match env.get_java_vm() {
        Ok(vm) => {
            if let Ok(mut slot) = JAVA_VM.lock() {
                *slot = Some(vm);
            }
            true
        }
        Err(_) => false,
    }
}

/// Keeps a reference to the Kotlin callback and installs the sink the first time it is called.
pub fn install_callback(env: &mut JNIEnv, callback: &JObject) -> bool {
    let Ok(reference) = env.new_global_ref(callback) else { return false };
    match CALLBACK.lock() {
        Ok(mut slot) => *slot = Some(reference),
        Err(_) => return false,
    }
    let _ = bridge::install_sink(Box::new(JniSink));
    true
}

pub fn clear_callback() {
    if let Ok(mut slot) = CALLBACK.lock() {
        *slot = None;
    }
}

/// Detaches the loop thread from the JVM when it is about to die.
pub fn detach_current_thread() {
    if let Some(vm) = JAVA_VM.lock().ok().and_then(|slot| slot.clone()) {
        unsafe { vm.detach_current_thread() }
    }
}

struct JniSink;

impl HostSink for JniSink {
    fn ready(&self) {
        call(|env, callback| {
            let _ = env.call_method(callback, "onReady", "()V", &[]);
        });
    }

    fn frame(&self, frames_per_second: f32, frame_count: i64) {
        call(|env, callback| {
            let _ = env.call_method(
                callback,
                "onFrame",
                "(FJ)V",
                &[JValue::Float(frames_per_second), JValue::Long(frame_count)],
            );
        });
    }

    fn message(&self, target: &str, method: &str, payload: &str) {
        call(|env, callback| {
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

    fn error(&self, message: &str) {
        call(|env, callback| {
            let Ok(payload) = env.new_string(message) else { return };
            let _ = env.call_method(callback, "onError", "(Ljava/lang/String;)V", &[JValue::Object(payload.as_ref())]);
        });
    }
}

/// Runs `action` on a JVM-attached render thread with the current callback, if either is missing.
fn call(action: impl FnOnce(&mut JNIEnv, &GlobalRef)) {
    let Some(vm) = JAVA_VM.lock().ok().and_then(|slot| slot.clone()) else { return };
    let Ok(slot) = CALLBACK.lock() else { return };
    let Some(callback) = slot.as_ref() else { return };
    let Ok(mut env) = vm.attach_current_thread_permanently() else { return };
    action(&mut env, callback);
    if env.exception_check().unwrap_or(false) {
        let _ = env.exception_describe();
        let _ = env.exception_clear();
    }
}
