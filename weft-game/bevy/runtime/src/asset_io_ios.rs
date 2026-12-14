//! Asset reader backed by the app bundle.
//!
//! On iOS an app ships its resources inside its `.app` directory, next to the executable: an Xcode
//! target that copies `assets/` as a folder resource gives `WeftDemo.app/assets/…`. Bevy's own
//! `FileAssetReader` guesses a root from `CARGO_MANIFEST_DIR` and the current directory, neither of
//! which exists on a device, so this reader resolves one root once and stops there.
//!
//! The paths Bevy hands us are relative to the source root; anything absolute or climbing out of the
//! bundle is refused rather than resolved, so an asset name cannot read outside the app.

use std::path::{Component, Path, PathBuf};

use bevy::asset::io::{AssetReader, AssetReaderError, PathStream, Reader, VecReader};

/// `…/WeftDemo.app/assets`, or `None` when the process runs outside a bundle.
fn asset_root() -> Option<PathBuf> {
    let executable = std::env::current_exe().ok()?;
    // `…/WeftDemo.app/WeftDemo` → `…/WeftDemo.app`
    let bundle = executable.parent()?;
    Some(bundle.join("assets"))
}

fn resolve(path: &Path) -> Option<PathBuf> {
    if path.is_absolute() || path.components().any(|component| matches!(component, Component::ParentDir)) {
        return None;
    }
    asset_root().map(|root| root.join(path))
}

fn read_bytes(path: &Path) -> Option<Vec<u8>> {
    std::fs::read(resolve(path)?).ok()
}

pub struct BundleAssetReader;

impl AssetReader for BundleAssetReader {
    async fn read<'a>(&'a self, path: &'a Path) -> Result<impl Reader + 'a, AssetReaderError> {
        // An absolute path has no root to resolve against; the scene only ever asks for relative
        // names, so this is a rejection rather than a lookup.
        if resolve(path).is_none() {
            return Err(AssetReaderError::NotFound(path.to_path_buf()));
        }
        read_bytes(path)
            .map(VecReader::new)
            .ok_or_else(|| AssetReaderError::NotFound(path.to_path_buf()))
    }

    async fn read_meta<'a>(&'a self, path: &'a Path) -> Result<impl Reader + 'a, AssetReaderError> {
        let meta_path = meta_path_for(path);
        read_bytes(&meta_path)
            .map(VecReader::new)
            .ok_or(AssetReaderError::NotFound(meta_path))
    }

    async fn read_directory<'a>(&'a self, path: &'a Path) -> Result<Box<PathStream>, AssetReaderError> {
        // A shipped app never watches or hot-reloads its assets, which is the only caller of this.
        Err(AssetReaderError::NotFound(path.to_path_buf()))
    }

    async fn is_directory<'a>(&'a self, path: &'a Path) -> Result<bool, AssetReaderError> {
        Ok(resolve(path).is_some_and(|full| full.is_dir()))
    }
}

/// `assets/car/sedan.glb` → `assets/car/sedan.glb.meta`, matching the Android reader.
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
