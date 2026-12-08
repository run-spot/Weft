# feature-media - the media capability tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-media` module only.

## Role

This module demonstrates `weft-media`: one system photo picker and one system camera launcher whose
selection count, longest side, encoder quality, and format are chosen on the page, the state machine
each launcher reports, and the images the library returned with their name, MIME type, pixel size,
and encoded size. The page keeps the last images in `DemoMediaStore` (app state in `:demo-core`) and
says plainly that nothing is uploaded and nothing is written to disk.

## Entry points

- `MediaDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 80`, badge `MEDIA`.
- `MediaDemoScreen` - request card, pick/capture card, result card, app-state card, event log.
- `MediaDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` and `run.thespot.weft:weft-media`. The picker registers an Android
activity-result contract, so the host must be a `ComponentActivity` (the demo's `MainActivity` is a
`FragmentActivity`, which is one).

## Rules

- Never declare `android.permission.CAMERA` in the demo manifest and never request a library
  permission: the picker runs out of process and the capture goes through the camera app.
- Never claim the original size of a pick. The launcher reports the processed bytes only, so the
  page shows the returned size and, separately, the size the transform expects from a known input.
- Show `Cancelled` as a decision and `Failed` with its `WeftMediaFailureReason`; a partial
  multi-selection is `Failed` and carries no images.
- Do not decode a thumbnail here: `ByteArray` to `ImageBitmap` has no precedent in this repository
  and needs a platform decoder decision.
- Keep the `@Preview`; it renders against `DemoPreview`, where no launcher can present a sheet.

## Verification

```sh
./gradlew -p demo :feature-media:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
./gradlew -p demo :composeApp:compileKotlinIosSimulatorArm64
```
