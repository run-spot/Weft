//! Raw-window glue: turn the `Surface` handed over from Kotlin into the handle Bevy's renderer
//! needs, without winit.
//!
//! `SurfaceHolder.Callback` (Kotlin) → `ANativeWindow_fromSurface` (JNI) → [`AndroidSurface`]
//! (this module) → `RawHandleWrapper` on the Bevy window entity → `wgpu` surface.
//!
//! `ANativeWindow_fromSurface` takes its own reference on the buffer queue, so the Java `Surface`
//! object does not have to outlive the render loop. The reference is released exactly once, when
//! the last clone of [`AndroidSurface`] is dropped (or [`AndroidSurface::release`] is called).

use std::ffi::c_void;
use std::ptr::NonNull;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};

use raw_window_handle::{
    AndroidDisplayHandle, AndroidNdkWindowHandle, DisplayHandle, HandleError, HasDisplayHandle,
    HasWindowHandle, RawDisplayHandle, RawWindowHandle, WindowHandle,
};

/// Owns one reference on an `ANativeWindow`.
pub struct AndroidSurfaceInner {
    window: NonNull<c_void>,
    released: AtomicBool,
}

// The pointer is a process-wide native handle; it is safe to move between threads and to read the
// size from any thread (the NDK documents `ANativeWindow_*` as thread-safe for these calls).
unsafe impl Send for AndroidSurfaceInner {}
unsafe impl Sync for AndroidSurfaceInner {}

impl AndroidSurfaceInner {
    fn release(&self) {
        if !self.released.swap(true, Ordering::SeqCst) {
            unsafe { ndk_sys::ANativeWindow_release(self.window.as_ptr() as *mut ndk_sys::ANativeWindow) };
        }
    }

    /// Buffer size in physical pixels.
    pub fn size(&self) -> (u32, u32) {
        unsafe {
            let w = ndk_sys::ANativeWindow_getWidth(self.window.as_ptr() as *mut ndk_sys::ANativeWindow);
            let h = ndk_sys::ANativeWindow_getHeight(self.window.as_ptr() as *mut ndk_sys::ANativeWindow);
            (w.max(1) as u32, h.max(1) as u32)
        }
    }
}

impl Drop for AndroidSurfaceInner {
    fn drop(&mut self) {
        self.release();
    }
}

/// Cheap, cloneable handle to the Android window buffer queue.
#[derive(Clone)]
pub struct AndroidSurface(Arc<AndroidSurfaceInner>);

impl AndroidSurface {
    /// Takes ownership of an `ANativeWindow*` that already carries a reference
    /// (that is what `ANativeWindow_fromSurface` returns).
    pub fn from_raw(window: *mut c_void) -> Option<Self> {
        NonNull::new(window).map(|window| Self(Arc::new(AndroidSurfaceInner { window, released: AtomicBool::new(false) })))
    }

    pub fn size(&self) -> (u32, u32) {
        self.0.size()
    }

    pub fn release(&self) {
        self.0.release();
    }
}

impl HasWindowHandle for AndroidSurface {
    fn window_handle(&self) -> Result<WindowHandle<'_>, HandleError> {
        // SAFETY: the `ANativeWindow` is kept alive by `self` for as long as the handle is used.
        let handle = AndroidNdkWindowHandle::new(self.0.window);
        Ok(unsafe { WindowHandle::borrow_raw(RawWindowHandle::AndroidNdk(handle)) })
    }
}

impl HasDisplayHandle for AndroidSurface {
    fn display_handle(&self) -> Result<DisplayHandle<'_>, HandleError> {
        // Android has no display-server concept; `AndroidDisplayHandle` is a unit handle.
        Ok(unsafe { DisplayHandle::borrow_raw(RawDisplayHandle::Android(AndroidDisplayHandle::new())) })
    }
}
