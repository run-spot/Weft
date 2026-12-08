# `:weft-media` Library

## Role

`weft-media` gives a Weft app one Compose contract for taking a picture and one for resizing it. It
is published as `run.thespot.weft:weft-media` and covers the system photo picker on Android
(`ActivityResultContracts.PickVisualMedia`) and iOS (`PHPickerViewController`), the system camera on
Android (`ActivityResultContracts.TakePicture` through the module's own `FileProvider`) and iOS
(`UIImagePickerController`), and an image resize and re-encode step on Android (`Bitmap`), iOS
(`UIImage`), and Desktop (`ImageIO`).

The module owns the presentation and the encoding, not the photo library. It asks for no library
permission on either mobile platform, holds no camera session, and keeps no copy of a picked item
after the result is delivered: the bytes the app receives are the app's to upload or discard.

The module contributes no `WeftPlugin`: a picker is a screen-scoped launcher tied to an activity
result contract or a presented view controller, exactly as `:weft-ads` owns a surface without a
plugin.

## Entry points

- `WeftMediaRequest.kt` — `WeftMediaSource`, `WeftImageFormat`, `WeftImageSize`, the transform with
  its `scaledSizeOf`, `WeftPhotoPickerRequest`, and `WeftCameraRequest`.
- `WeftMediaResult.kt` — `WeftPickedImage` (the encoded bytes with their name, MIME type, and size)
  and `WeftMediaResult` (`Success`, `Cancelled`, `Failed`).
- `WeftMediaState.kt` — `WeftMediaState` and the shared session machine behind every launcher.
- `WeftMediaLauncher.kt` — `WeftMediaLauncher`, `WeftPhotoPickerLauncher`, `WeftCameraLauncher`,
  `rememberWeftPhotoPicker`, `rememberWeftCamera`, and the unsupported launcher.
- `WeftImageProcessor.kt` — `WeftImageProcessor`, `WeftProcessedImage`, and
  `createWeftImageProcessor()`.
- `WeftMediaFailure.kt` — `WeftMediaFailure`, `WeftMediaFailureReason`, and `WeftMediaException`.
- `androidMain` — `AndroidWeftImageProcessor`, `AndroidMediaReader`, the picker and camera
  launchers, `src/androidMain/AndroidManifest.xml` with the capture `FileProvider`, and
  `res/xml/weft_media_file_paths.xml`.
- `iosMain` — `IosWeftImageProcessor`, `IosPhotoPickerLauncher`, `IosCameraLauncher`, and the
  presenter lookup that unwinds the presented view-controller chain.
- `jvmMain` — `DesktopWeftImageProcessor` and the unsupported Desktop launchers.
- `wasmJsMain` — the unsupported Web launchers and processor.

## Dependencies and hierarchy

This leaf depends on `:weft-core` for the Compose dependencies it already exposes, and adds Compose
runtime and ui; `kotlinx-coroutines-core` is an `api` dependency because the launchers expose
`StateFlow` and the processor is a `suspend` function. Android adds `androidx.activity:activity-compose`
for the activity-result contracts (and `androidx.core`'s `FileProvider` with it) and
`kotlinx-coroutines-android`; iOS uses `PhotosUI` and `UIKit` from the platform, and Desktop uses
the JDK's `java.desktop`; Web adds nothing. No other Weft leaf depends on this module. It sits under
[the repository guide](../AGENTS.md) and is aligned by `:weft-bom` in the coordinated release.

## Platform boundaries

- `commonMain` — requests, results, the state machine, the launcher contracts, and the processor
  contract. No `Context`, `Activity`, `Uri`, UIKit, `UIImage`, DOM, or AWT type appears here.
- `androidMain` — the picker and camera launchers register an `ActivityResultContract`, so the host
  must be a `ComponentActivity`; the camera needs the merged `FileProvider` declaration the module's
  manifest contributes. The processor reads bounds first and decodes with a power-of-two sample so a
  large original is never fully allocated, applies EXIF orientation to the pixels, and encodes
  through `Bitmap.compress`.
- `iosMain` — `PHPickerViewController` and `UIImagePickerController` are presented from the topmost
  view controller of the key window of the app's connected scene; a host that has not adopted
  scenes (a plain `AppDelegate` window) falls back to the app-level `UIApplication.keyWindow`
  Apple deprecated in iOS 13, which is `nil` in a scene-based app and so only answers last. Both
  hold their delegate weakly, so the launcher keeps the only strong reference. The picker's
  per-item payloads are collected under a lock and the collection expires after 30 seconds, so an
  item whose `NSItemProvider` never calls back fails the selection instead of leaving it in
  `Processing`. The processor redraws through `UIGraphicsImageRenderer` with `scale = 1.0` and
  encodes with `UIImageJPEGRepresentation`/`UIImagePNGRepresentation`; it reports the pixel size the
  redraw produced, not the size it asked for.
- `jvmMain` — no system picker or camera exists in a Desktop window, so those launchers report
  `Unsupported`; the processor is fully implemented through ImageIO and refuses WebP, which a stock
  JDK cannot encode.
- `wasmJsMain` — every launcher and the processor report `Unsupported`; a page that reads a file
  input or captures with `getUserMedia` owns its own encoding.

## Rules

- Keep `Context`, `Activity`, `Uri`, UIKit, DOM, and AWT types out of `commonMain`; only a platform
  source set may import them.
- Never request a library permission on the app's behalf. Android picks through the system photo
  picker and iOS through `PHPickerViewController` so no library grant is needed; an app that declares
  `android.permission.CAMERA` or omits `NSCameraUsageDescription` owns that consequence.
- A dismissal is `WeftMediaResult.Cancelled`, never `Failed`; a partial multi-selection is `Failed`
  so a screen cannot upload half of what the user chose.
- Never wait forever for the platform: the iOS picker expires its per-item payload collection after
  30 seconds, and Android caps `maxSelection` at the device picker's own limit before the contract
  sees it, so neither an unanswered item nor an oversized count reaches the app as a hang or as a
  framework exception message.
- A transform only shrinks: `scaledSizeOf` never enlarges an image that already fits, and every
  processor keeps the aspect ratio the transform computed.
- A format a platform cannot encode is `WeftMediaFailureReason.UnsupportedFormat`, never a silent
  re-encode under the requested MIME type.
- The capture file lives in the app cache and is deleted after it is read; the module's `FileProvider`
  exposes only `cacheDir/weft-media/`.

## Verification

```bash
./gradlew :weft-media:compileKotlinJvm :weft-media:compileKotlinWasmJs :weft-media:jvmTest
./gradlew :weft-media:compileKotlinAndroid
./gradlew :weft-media:linkDebugFrameworkIosArm64 :weft-media:compileKotlinIosSimulatorArm64
./gradlew :weft-media:check
./gradlew verify   # root verification, including the BOM and publication metadata
```

`check` runs the shared tests, the Desktop ImageIO tests, the iOS compilation, and the publication
metadata checks. The shared tests cover the transform math, the request and result validation, the
session machine, and the file-name rule; `jvmTest` re-encodes a generated image and asserts the
resulting size and MIME type. `iosTest` measures the pixels it gets back for the resize paths and
names the device scale in one case, so a renderer left at the screen scale cannot inflate the file
behind the reported size; it needs an Apple Silicon host
(`./gradlew :weft-media:iosSimulatorArm64Test`) — an Intel Mac links the test binary but skips the
run. A live pick and a live capture need a device or a camera app, so no CI
job claims one.
