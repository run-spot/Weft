---
name: weft-icon
description: "Give a Weft app its launcher icon: generate Android adaptive layers, iOS AppIcon.appiconset, and Desktop/Web icons with the zero-AI iconkit-cli, place them in the app shells, and verify the resource references. Use whenever an app needs an icon, a themed or monochrome icon, or its first store-ready identity."
---

# Weft Icon

An app icon is an app-owned asset. Weft publishes no icon generator, no Gradle plugin, and no
artifact for it. Icons are generated once by the zero-AI `run-spot/iconkit-cli`, committed beside
the app shells, and then read by the Android, iOS, Desktop, and Web toolchains like any other
resource.

## The rule that decides the shape of the work

Generate, place, and verify references. Three parts, in that order, and none of them is optional:

1. **Generate** all selected targets with one command, into a temporary directory outside the
   project.
2. **Place** the output in the shell that owns each platform's resources. A file that sits in the
   wrong directory is invisible to the build; nothing reports it.
3. **Verify** the resource references the platform actually resolves: the manifest attributes on
   Android, the asset-catalog name on iOS, and a look at `preview.png` before anything else.

`iconkit-cli` is a terminal tool for the developer and the agent, never an app dependency. Do not
add it to `gradle/libs.versions.toml`, `settings.gradle.kts`, any `build.gradle.kts`, or
`harness/dependency-policy.json`. It is not a Gradle or Kotlin dependency, it is not part of the
required stack, and an app build must never need Node.js. Record nothing in the app's `WEFT.md`
either: an icon does not change the profile, the module layout, or the dependency policy.

The generator is deterministic: the same spec produces the same pixels, offline, with no AI call,
no prompt, and no network after the package is installed. So generate once, commit the PNGs and XML,
and let the diff be reviewed as assets. Do not generate icons in a Gradle task or in CI.

## Run it

Node 20 or newer is required; `npx` fetches the package the first time, and later runs use the npm
cache.

```bash
npx --yes github:run-spot/iconkit-cli generate \
    --symbol car --set lucide --bg "#1E88E5" --monochrome --preview \
    --platforms android,ios,desktop,web --out /tmp/app-icons
```

Run it from the `github:` form. The npm name `iconkit-cli` belongs to an unrelated package that
installs a different tool, so a bare `npx iconkit-cli` gives you someone else's CLI; use the
GitHub form until run-spot publishes under its own name.

Add `--json` when another step reads the result: it prints a single manifest (`outDir`, `spec`,
`resolvedSymbol`, `preview`, and every `files` entry with its pixel size) and nothing else on
stdout. Exit code `0` is success and `1` is a validation or runtime error with an `iconkit:` message
on stderr.

## Choose the source

| Flag | Use |
| --- | --- |
| `--symbol <name> [--set auto\|material\|lucide]` | A bundled icon. `auto` searches Material Symbols, then Lucide |
| `--text <1-3 chars>` | A monogram, rendered with the bundled Poppins Bold |
| `--emoji <emoji>` | An emoji from the bundled Twemoji set |
| `--image <path.png\|.svg>` | The app's own mark. Keep the source file in the app repository |

Search before guessing a name; a missing symbol fails the run instead of drawing a placeholder:

```bash
npx --yes github:run-spot/iconkit-cli search gauge --limit 5
npx --yes github:run-spot/iconkit-cli sets
```

A symbol beats a monogram for a tool-like app, and a monogram beats a symbol when the name is the
brand. An emoji is a prototype choice, not a store icon: its license is CC-BY 4.0 and its style is
fixed.

## Colors, mask, and safe zone

| Flag | Meaning | Default |
| --- | --- | --- |
| `--bg "#RRGGBB"` | Solid background | `#2563EB` |
| `--gradient "#hex1,#hex2[,angle]"` | Linear gradient background | — |
| `--fg-color "#RRGGBB"` | Symbol and text color | `#FFFFFF` |
| `--padding <0-45>` | Safe-zone padding percent per side | `22` |
| `--shape squircle\|circle\|rounded\|square` | Mask for iOS, Desktop, Web, and legacy Android | `squircle` |
| `--monochrome` | Android 13+ themed layer and its XML entry | off |
| `--platforms <list>` | Any of `android,ios,desktop,web` | all four |
| `--preview` | Also write `preview.png` | off |
| `--ios-all-sizes` | Legacy 18-entry iOS size matrix | off |

Every icon is laid out on a 108-unit canvas that matches Android's `108dp` adaptive
specification, and a launcher mask guarantees only the center 66 units. The default `--padding 22`
keeps the artwork inside that zone for circle, squircle, and rounded masks. Reduce the padding only
for artwork that is deliberately edge-to-edge, and look at the preview before deciding.

Use `--monochrome` for any app that will ship on Android 13 or later: without it the adaptive XML
has no `<monochrome>` layer, so the launcher has nothing to draw for a themed icon and the app stays
unthemed while the rest of the home screen is tinted.

## What it writes

```text
<out>/
├── android/res/
│   ├── mipmap-anydpi-v26/ic_launcher.xml, ic_launcher_round.xml
│   └── mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/
│       ic_launcher_background.png, ic_launcher_foreground.png,
│       ic_launcher_monochrome.png (with --monochrome),
│       ic_launcher.png, ic_launcher_round.png
├── ios/Assets.xcassets/AppIcon.appiconset/{AppIcon.png (1024×1024), Contents.json}
├── desktop/icon.png (512×512)
├── web/{favicon.ico, apple-touch-icon.png, icon-192.png, icon-512.png}
└── preview.png (1184×364, with --preview)
```

## Place it in a Weft app

Generate into `/tmp` and copy only the targets the app selected. The shell names below are the ones
a Weft scaffold writes; a hand-built project uses the module that owns the same file.

### Android

```bash
cp -R /tmp/app-icons/android/res/mipmap-* androidApp/src/main/res/
```

- The destination is the module that owns `AndroidManifest.xml`: `androidApp/src/main/res/` in a
  scaffolded app, or `composeApp/src/androidMain/res/` when a CMP profile keeps its manifest and
  Android sources in `composeApp`.
- Copy all five density folders and both `mipmap-anydpi-v26` XMLs. The XMLs are the adaptive icon
  used on API 26 and later; the density `ic_launcher.png` and `ic_launcher_round.png` are the
  legacy icons below that. `*_background` and `*_foreground` are referenced by name from the XML,
  so a partial copy breaks the resource link; `*_monochrome` exists only when `--monochrome` ran.
- Reference them from the `<application>` element, because the Weft scaffold's manifest declares
  neither attribute and an app that only copies files keeps the default Android icon:

  ```xml
  <application
      android:label="..."
      android:icon="@mipmap/ic_launcher"
      android:roundIcon="@mipmap/ic_launcher_round">
  ```

### iOS

```bash
mkdir -p iosApp/iosApp/Assets.xcassets
cp -R /tmp/app-icons/ios/Assets.xcassets/AppIcon.appiconset iosApp/iosApp/Assets.xcassets/
```

- The catalog must belong to the app target's resources, and the target's App Icon setting must be
  `AppIcon` (`ASSETCATALOG_COMPILER_APPICON_NAME = AppIcon`). The Weft scaffold writes
  `iosApp/iosApp/` sources but no Xcode project, so set this when the project is created and state
  it in the report.
- The default output is one 1024×1024 universal tile, which is what a current Xcode wants. Add
  `--ios-all-sizes` only when the deployment target still needs the 18-entry matrix.

### Desktop and Web

- Desktop: copy `desktop/icon.png` to `desktopApp/src/jvmMain/resources/icon.png` and pass it to the
  entry point's `Window(icon = ...)`. A window icon is optional polish, and it must not break the
  other targets.
- Web: copy `web/favicon.ico`, `apple-touch-icon.png`, `icon-192.png`, and `icon-512.png` beside
  `webApp/src/wasmJsMain/resources/index.html`, then reference them there:

  ```html
  <link rel="icon" href="favicon.ico">
  <link rel="apple-touch-icon" href="apple-touch-icon.png">
  ```

## Verify

- Look at `preview.png` first. It shows Android circle, Android squircle, Android monochrome, and
  iOS AppIcon side by side, which is the fastest way to catch a symbol that disappears at small
  sizes, a monogram that is off-center, or artwork the mask clips.
- Confirm `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml` exist and that every
  `@mipmap/...` name inside them has a file in each density folder, and that the manifest points at
  `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`.
- Confirm the iOS asset catalog holds `AppIcon.png` and `Contents.json` and sits in the app target.
- No Weft task reads launcher resources. `verifyWeftPlugins`, `verifyWeftDependencies`,
  `verifyWeftAgents`, and `verifyWeftTargets` cover plugins, dependencies, module landmarks, and
  target shells, so a green build does not prove the icon is wired. The remaining check is an
  installed app on a device or emulator with the launcher icon visible.
- Report an icon as generated but unverified when it was never seen on a launcher, and name the
  platforms you placed it for.

## Modules and landmarks

An icon adds no module, so it adds no `AGENTS.md` landmark. Keep generated assets under the shell
that owns them (`androidApp/src/main/res/`, `iosApp/iosApp/Assets.xcassets/`), never at the project
root or in a `shared/`-style directory: module ownership is what `verifyWeftAgents` and the
architecture rules describe, and a stray asset directory is invisible to both.

## Verification commands

~~~bash
npx --yes github:run-spot/iconkit-cli generate ... --preview --out /tmp/app-icons
./scripts/verify.sh                       # in this repository
./gradlew :androidApp:assembleDebug       # in the app, after placing Android resources
~~~
