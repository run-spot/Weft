//! The Kotlin ↔ Rust bridge, shared by both hosts.
//!
//! Kotlin → Rust goes through a queue that the Bevy schedule drains once per frame, so no
//! platform call ever happens on the render loop's critical path. Rust → Kotlin goes through the
//! [`HostSink`] the platform installed before the loop started: a JNI callback on Android, a C
//! function pointer on iOS. Those reports can come from the render thread, so each sink hops to the
//! host's main queue/looper before it touches the controller or Compose.

use std::sync::{Mutex, OnceLock};

/// One message from Kotlin, drained by the scene on its next frame.
#[derive(Clone, Debug)]
pub struct Command {
    pub target: String,
    pub method: String,
    pub payload: String,
}

/// The platform's reverse channel.
///
/// Implementations must be thread-safe: every method is called from the render thread. Installing a
/// second sink is refused, because the process keeps one loop at a time; a platform that needs a new
/// callback (a second surface in the same process) replaces the callback inside its own sink.
pub trait HostSink: Send + Sync {
    /// The first frame is on screen.
    fn ready(&self);

    /// A frame statistics tick, reported a few times per second rather than every frame.
    fn frame(&self, frames_per_second: f32, frame_count: i64);

    /// A game-level message for the host (for example the echo of a scene command).
    fn message(&self, target: &str, method: &str, payload: &str);

    /// The loop failed, or the runtime rejected a command.
    fn error(&self, message: &str);
}

static SINK: OnceLock<Box<dyn HostSink>> = OnceLock::new();
static COMMANDS: Mutex<Vec<Command>> = Mutex::new(Vec::new());

/// Installs the platform sink; `false` when one was already installed.
pub fn install_sink(sink: Box<dyn HostSink>) -> bool {
    SINK.set(sink).is_ok()
}

fn with_sink(action: impl FnOnce(&dyn HostSink)) {
    if let Some(sink) = SINK.get() {
        action(sink.as_ref());
    }
}

pub fn ready() {
    with_sink(|sink| sink.ready());
}

pub fn frame(frames_per_second: f32, frame_count: i64) {
    with_sink(|sink| sink.frame(frames_per_second, frame_count));
}

pub fn message(target: &str, method: &str, payload: &str) {
    with_sink(|sink| sink.message(target, method, payload));
}

pub fn error(message: &str) {
    with_sink(|sink| sink.error(message));
}

pub fn push_command(target: String, method: String, payload: String) {
    if let Ok(mut queue) = COMMANDS.lock() {
        queue.push(Command { target, method, payload });
    }
}

/// Takes everything Kotlin sent since the last frame.
pub fn drain_commands() -> Vec<Command> {
    match COMMANDS.lock() {
        Ok(mut queue) => std::mem::take(&mut *queue),
        Err(_) => Vec::new(),
    }
}
