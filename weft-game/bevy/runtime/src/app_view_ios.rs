//! Raw-window glue for iOS: the `UIView` Kotlin hands over becomes the handle Bevy's renderer needs,
//! without winit.
//!
//! `MTKView` (Kotlin, `iosMain`) → `objcPtr()` → [`IosSurface`] (this module) → `RawHandleWrapper` on
//! the Bevy window entity → `wgpu` Metal surface.
//!
//! The view is owned by UIKit: Compose places it in its own hierarchy and releases it when the
//! screen leaves the composition. This struct therefore keeps no reference and frees nothing; the
//! loop must be stopped ([`crate::ffi_ios::weft_bevy_ios_destroy`]) before Kotlin drops the view, and
//! the JNI/ObjC side orders the two that way.
//!
//! wgpu's Metal backend reads the view's backing layer, so the `UIView` must be one whose layer is a
//! `CAMetalLayer` — `MTKView` is exactly that, which is why Kotlin builds one instead of a plain
//! `UIView`.

use std::ffi::c_void;
use std::ptr::NonNull;

use raw_window_handle::{
    DisplayHandle, HandleError, HasDisplayHandle, HasWindowHandle, RawDisplayHandle, RawWindowHandle, UiKitDisplayHandle,
    UiKitWindowHandle, WindowHandle,
};

/// The `UIView` pointer Compose hosts, borrowed for as long as the surface lives.
#[derive(Clone, Copy)]
pub struct IosSurface {
    view: NonNull<c_void>,
}

// The pointer addresses a UIKit object that lives on the main thread while the render loop reads it
// from its own thread. wgpu only asks the layer for a drawable and presents into it, and UIKit
// documents the layer as usable from a rendering thread; the handle type itself carries no state.
unsafe impl Send for IosSurface {}
unsafe impl Sync for IosSurface {}

impl IosSurface {
    /// Borrows a `UIView*` that outlives the loop; `None` when the host passed no view.
    pub fn from_view(view: *mut c_void) -> Option<Self> {
        NonNull::new(view).map(|view| Self { view })
    }
}

impl HasWindowHandle for IosSurface {
    fn window_handle(&self) -> Result<WindowHandle<'_>, HandleError> {
        // SAFETY: the view is kept alive by UIKit for as long as the loop runs (see module docs).
        let handle = UiKitWindowHandle::new(self.view);
        Ok(unsafe { WindowHandle::borrow_raw(RawWindowHandle::UiKit(handle)) })
    }
}

impl HasDisplayHandle for IosSurface {
    fn display_handle(&self) -> Result<DisplayHandle<'_>, HandleError> {
        // iOS has one screen and no display-server handle, so the UiKit display handle is a unit.
        Ok(unsafe { DisplayHandle::borrow_raw(RawDisplayHandle::UiKit(UiKitDisplayHandle::new())) })
    }
}
