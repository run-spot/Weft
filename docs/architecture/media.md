# Media

`:weft-media` gives a Weft app one contract for taking a picture and one for making it small enough
to send. It covers the system photo picker, the system camera, and a resize and re-encode step on
Android, iOS, and Desktop. The shared contract knows about a request, a result, and a failure; it
never knows about an `Activity`, a `PHPickerViewController`, or a `Bitmap`.

## Why a separate leaf

A picker is a screen-scoped launcher with an activity-result contract or a presented view
controller, not a process-wide capability, so the module contributes no `WeftPlugin`. A screen
remembers the launcher it needs, exactly as it remembers a web view or an ad banner, and the
launcher dies with the composition. That keeps the photo library out of the app graph and lets a
preview, a unit test, and a Desktop build run without a device camera.

## The shared contract

| Type | Purpose |
| --- | --- |
| `WeftPhotoPickerRequest` | `maxSelection` and the transform applied to each picked image. |
| `WeftCameraRequest` | The transform applied to the captured image. |
| `WeftImageTransform` | `maxDimensionPx`, `quality`, `format`, and `scaledSizeOf(width, height)`. |
| `WeftMediaLauncher` | `launch()` and `state: StateFlow<WeftMediaState>`. |
| `WeftPhotoPickerLauncher` / `WeftCameraLauncher` | The picker and camera variants of the launcher. |
| `WeftMediaResult` | `Success(images)`, `Cancelled`, or `Failed(failure)`. |
| `WeftPickedImage` | The encoded bytes with their id, source, MIME type, name, and pixel size. |
| `WeftImageProcessor` | `process(bytes, transform)` for bytes the app already holds. |
| `WeftMediaFailure` | A normalized reason and diagnostic text. |

`rememberWeftPhotoPicker(request, onResult)` and `rememberWeftCamera(request, onResult)` create the
launchers. A screen calls `launch()` from a button and reads `state` when it needs to disable the
button or show progress; the outcome also arrives through `onResult`.

A transform only shrinks. `scaledSizeOf` caps the longer side at `maxDimensionPx`, keeps the aspect
ratio, rounds to the nearest pixel, and never enlarges an image that already fits. Orientation is
applied on the way through, so a camera photo whose rotation lives in EXIF arrives upright with the
rotation baked into the pixels.

A multi-selection is all or nothing: every selected item has to come back before the app receives
anything, and one item the picker cannot load fails the whole selection, because a screen that
uploaded half of it would silently drop the rest. Both mobile pickers therefore bound the parts of
the wait an app cannot see. Android caps `maxSelection` at the device picker's own limit
(`MediaStore.getPickImagesMaxLimit()`) instead of handing the contract a count it refuses with a
framework message. iOS waits at most 30 seconds for the bytes of every item, so an iCloud-only photo
whose download never finishes fails the selection instead of leaving the state in `Processing` for
the rest of the app's life.

## Platform matrix

| Platform | Photo picker | Camera | Resize and encode |
| --- | --- | --- | --- |
| Android | `ActivityResultContracts.PickVisualMedia` / `PickMultipleVisualMedia` | `ActivityResultContracts.TakePicture` through the module's `FileProvider` | `BitmapFactory` with a sampled decode, EXIF rotation, `Bitmap.compress` |
| iOS | `PHPickerViewController` from the scene's key window (the app key window when the host has no scene) | `UIImagePickerController` | `UIGraphicsImageRenderer` at scale 1, `UIImageJPEGRepresentation` / `UIImagePNGRepresentation` |
| Desktop (JVM) | `Unsupported` | `Unsupported` | ImageIO scale and JPEG/PNG write |
| Web (`wasmJs`) | `Unsupported` | `Unsupported` | `Unsupported` |

`Unsupported` is a reported failure, not a silent no-op: the launcher calls `onResult` with
`WeftMediaFailureReason.Unsupported` and leaves the state at `Failed`, so a shared screen can show
its own message. Desktop keeps a fully working processor, because an app that opens its own file
dialog can hand the bytes to `createWeftImageProcessor()`.

## Permissions

The picker needs none. Android's photo picker runs out of process and returns a read grant for the
chosen items only; `PHPickerViewController` does the same on iOS. Neither platform needs
`READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`, or `NSPhotoLibraryUsageDescription`.

The camera needs what the platform camera app or capture UI needs:

- Android: `TakePicture` delegates to the camera app, and the module writes the photo into its own
  cache through the `FileProvider` its manifest contributes. An app that declares
  `android.permission.CAMERA` in its own manifest has to hold that grant before the capture, because
  Android enforces a declared permission on the intent; an app that does not declare it needs
  nothing.
- iOS: the app declares `NSCameraUsageDescription` in `Info.plist`. Without the key iOS terminates
  the app when the capture UI is presented, so the app owns that string and its wording.

## Encoding support

| Format | Android | iOS | Desktop |
| --- | --- | --- | --- |
| `Jpeg` | `Bitmap.CompressFormat.JPEG` | `UIImageJPEGRepresentation` | ImageIO JPEG writer with the requested quality |
| `Png` | `Bitmap.CompressFormat.PNG` | `UIImagePNGRepresentation` | ImageIO PNG writer |
| `WebP` | `Bitmap.CompressFormat.WEBP_LOSSY` on API 30+, `WEBP` before | `UnsupportedFormat` | `UnsupportedFormat` |

A format a platform cannot encode reports `WeftMediaFailureReason.UnsupportedFormat`. The module
never writes one format's bytes under another format's MIME type, because a server that trusts the
content type would store a mislabelled file.

## Application setup

```kotlin
val picker = rememberWeftPhotoPicker(
    WeftPhotoPickerRequest(
        maxSelection = 3,
        transform = WeftImageTransform(maxDimensionPx = 1600, quality = 80),
    ),
) { result ->
    when (result) {
        is WeftMediaResult.Success -> upload(result.images)
        WeftMediaResult.Cancelled -> Unit
        is WeftMediaResult.Failed -> showMessage(result.failure.reason)
    }
}
Button(onClick = picker::launch) { Text("Add photos") }
```

The Android launchers register activity-result contracts, so the host must be a `ComponentActivity`
(or a `Fragment` host that provides a registry); the merged manifest contributes the capture
`FileProvider` with the authority `${applicationId}.weft.media.capture`, inside `<application>`
where the manifest merger accepts a component. No initialization call is needed on either mobile
platform. The path of a capture that is waiting for the camera app lives in the saved instance
state, so a rotation or a recreation while the camera is open still delivers the photo instead of
reporting a cancellation.

## Testing and verification

Shared tests cover the transform math, the request and result validation, the session state
machine, and the file-name rule. They also drive the payload collector the iOS picker finishes
through: every item answering, an item reporting an error, a second answer for one item, an index
outside the selection, a timeout after part of the selection arrived, and an answer that comes after
the timeout (`MEDIA-IOS-02`). `jvmTest` re-encodes generated images through ImageIO and asserts
the resulting size, MIME type, JPEG signature, alpha flattening, quality effect, and the two refusal
paths. `iosTest` draws its own inputs and pins the WebP refusal, the empty-input rule, and the
pixel size of six resize cases: a 12-megapixel photo, an image that already fits, one exactly at
the target, a 64-pixel thumbnail, a panorama, and PNG (twice, to show it ignores the quality
setting). Every case compares the reported size with the pixels the encoded bytes decode to, and
one case names the device scale outright, so a renderer left at the screen scale fails instead of
merely looking inconsistent. Those assertions need an Apple Silicon host
(`:weft-media:iosSimulatorArm64Test`); an Intel Mac links the test binary but skips the run, so the
pixel cases are compiled there and executed on an arm64 simulator or CI. `androidHostTest` covers
the handover of a pending capture file between the launcher that wrote it and the launcher a
recreation builds, and the cap that keeps a multi-select count inside the device picker's limit
(`MEDIA-AND-02`). A live pick and a live capture need a device or
a camera app, so no CI job claims one; the Apple
framework link proves the `PhotosUI` and `UIKit` imports compile on a macOS host.
