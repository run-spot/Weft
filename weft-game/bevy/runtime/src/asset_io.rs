//! Asset reader backed by Android's `AAssetManager`.
//!
//! Bevy 0.20 ships `bevy_asset::io::android::AndroidAssetReader`, but it reads through
//! `bevy_android::ANDROID_APP`, which is only populated by the GameActivity setup we deliberately
//! do not use. A plain `Activity` gives us an `AssetManager` object all the same, so we keep the
//! pointer we were handed in `nativePrepare` and read `assets/…` through it.

use std::ffi::CString;
use std::path::{Path, PathBuf};
use std::sync::OnceLock;

use bevy::asset::io::{AssetReader, AssetReaderError, PathStream, Reader, VecReader};

/// `AAssetManager*` kept as `usize` so the static stays `Sync`; it is only dereferenced in FFI.
static ASSET_MANAGER: OnceLock<usize> = OnceLock::new();

pub fn install(manager: *mut ndk_sys::AAssetManager) {
    if manager.is_null() {
        return;
    }
    let _ = ASSET_MANAGER.set(manager as usize);
}

fn manager() -> Option<*mut ndk_sys::AAssetManager> {
    ASSET_MANAGER.get().map(|value| *value as *mut ndk_sys::AAssetManager)
}

fn load_asset(path: &Path) -> Option<Vec<u8>> {
    let manager = manager()?;
    let path = CString::new(path.to_string_lossy().as_bytes()).ok()?;
    unsafe {
        let asset = ndk_sys::AAssetManager_open(manager, path.as_ptr(), ndk_sys::AASSET_MODE_BUFFER as i32);
        if asset.is_null() {
            return None;
        }
        let length = ndk_sys::AAsset_getLength(asset);
        let buffer = ndk_sys::AAsset_getBuffer(asset);
        let bytes = if buffer.is_null() || length <= 0 {
            None
        } else {
            Some(std::slice::from_raw_parts(buffer as *const u8, length as usize).to_vec())
        };
        ndk_sys::AAsset_close(asset);
        bytes
    }
}

pub struct AndroidAssetReader;

impl AssetReader for AndroidAssetReader {
    async fn read<'a>(&'a self, path: &'a Path) -> Result<impl Reader + 'a, AssetReaderError> {
        load_asset(path)
            .map(VecReader::new)
            .ok_or_else(|| AssetReaderError::NotFound(path.to_path_buf()))
    }

    async fn read_meta<'a>(&'a self, path: &'a Path) -> Result<impl Reader + 'a, AssetReaderError> {
        let meta_path = meta_path_for(path);
        load_asset(&meta_path)
            .map(VecReader::new)
            .ok_or(AssetReaderError::NotFound(meta_path))
    }

    async fn read_directory<'a>(&'a self, path: &'a Path) -> Result<Box<PathStream>, AssetReaderError> {
        // Directory listing is not needed by an app install (no asset hot reload on a phone).
        Err(AssetReaderError::NotFound(path.to_path_buf()))
    }

    async fn is_directory<'a>(&'a self, path: &'a Path) -> Result<bool, AssetReaderError> {
        Ok(load_asset(path).is_none())
    }
}

fn meta_path_for(path: &Path) -> PathBuf {
    let mut meta_path = path.to_path_buf();
    match path.extension() {
        Some(extension) => {
            let mut extension = extension.to_os_string();
            extension.push(".meta");
            meta_path.set_extension(extension);
        }
        None => {
            meta_path.set_extension("meta");
        }
    }
    meta_path
}
