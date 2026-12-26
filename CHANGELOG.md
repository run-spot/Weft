# Changelog

All notable changes to Weft are documented in this file. Earlier releases are described in their
GitHub release notes.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). The libraries carry a
semantic version supplied by the release tag; `weft-bom` carries a calendar version. While the major
version is `0`, a minor or patch release may still change behavior — every such change is listed under
**Changed**.

## [Unreleased]

## [0.13.0] - 2026-12-27 · `weft-bom:2026.12.27`

### Added

- Accessible `WeftIconButton` across all three design systems, including native Montage glass on iOS 26.

### Changed

- Custom design systems must implement `WeftDesignSystem.iconButton`. They can delegate to `WeftIconButtonDefaults.Content`.
- Approve Coil 3 core only and scope project dependency and import checks to exclude standalone nested builds.

## [0.12.2] - 2026-12-18 · `weft-bom:2026.12.19`

### Added

- `weft-navigation` adds `WeftHostBackEffect` and `WeftHostBackInput` for embedded hosts.
  A button can complete a back action, and a host with gesture samples can drive a preview
  or cancel it through the same Navigation 3 dispatcher. Apps opt in and own the SDK listener.

## [0.12.1] - 2026-12-18 · `weft-bom:2026.12.18`

### Fixed

- **Montage on iOS 26** keeps unselected tab labels centered under their icons on first layout.
  The native glass tab bar now receives fully configured items and reuses unchanged icons.

### Changed

- **`:weft-designsystem:montage` (bottom sheet)** — the Compose sheet now draws a drag handle:
  pulling it down past the threshold (or flinging it) slides the sheet away and calls
  `onDismissRequest`, and a shorter pull springs back. On wide windows (Web, Desktop) the sheet
  caps its width at 640 dp and centres over the scrim instead of stretching across the whole
  page; phone widths are unchanged. The iOS 26 glass sheet is untouched.

## [0.12.0] - 2026-12-16 · `weft-bom:2026.12.16`

A minor release that makes a screen's wait a designed state: the work that causes it is scheduled
inside a frame budget, the states it moves through are one model every leaf draws, and the result is
measurable frame by frame. It also ships the icon set an app needed an icon dependency for.

### Added

- **`:weft-core` (`WeftFrameBudget`, `#149`)** — a scheduler that runs queued units under a per-frame
  time budget (6 ms by default) and yields to the composition's `MonotonicFrameClock` between
  batches. Units carry a label, a `WeftWorkPriority` (`CriticalForFirstFrame` before `Deferrable`),
  and a `WeftCostHint`; a `Heavy` unit runs on a background dispatcher one at a time so a frame
  callback never blocks on it. `progress` reports `completed`/`total`, the running label, elapsed
  time, and whether timing is `Measured` or `TimeSliced`; `cancel()` stops the budget and keeps the
  counters it reached. `rememberWeftFrameBudget()` wires one to the composition and cancels it on
  dispose.
- **`:weft-core` (`WeftScreenState`, `#150`, `#152`)** — one screen state (`Idle`, `Loading(progress,
  message)`, `Ready`, `Empty(title, body, icon, action)`, `Failed(kind, message, detail, retry)`) that
  `WeftScreenStateHost` draws, applying the show/hide timing rules (`WeftStateTiming`: 300 ms before a
  wait draws, 400 ms minimum once it shows), choosing a skeleton for a cold entry and an overlay over
  drawn content for a refresh, and keeping content when a failure arrives after it. `WeftGameState`
  and `:weft-webview`'s `WeftWebLoadingState` map into it without being replaced.
- **`:weft-core` (`WeftIcons`)** — 37 stroked `ImageVector` marks (24 dp, 24 unit grid, 1.8f stroke,
  drawn black so the leaf tints them) covering chrome, actions, content, media, and status, including
  the direction-aware `Back` and `ChevronRight`. They live in `:weft-core` beside the design-system
  contract, so an app needs no icon dependency and no new module. Geometry is Lucide 1.2.163 under the
  ISC licence; see `THIRD_PARTY_NOTICES.md`.
- **`:weft-core` (`WeftPerfReport`, `#151`)** — an opt-in ring buffer of frame times with the worst
  frame, mean, p50/p95/p99, labelled long tasks (50 ms threshold), startup marks, and engine samples,
  plus a `summary()` for a bug report. `worstFrameAvailable` says when a source reported only
  averages, so a snapshot never invents a worst frame.
- **`:weft-core` (`stateView` with an icon, `loadingOverlay`, `WeftLoadingOverlay`)** — the state view
  takes a mark above its title, and the overlay draws a dimmed, token-driven determinate or
  indeterminate indicator over content that is already drawn.
- **`:weft-webview`** — `WeftWebLoadingState.toScreenState()` maps a page load onto the screen state.
- **`:weft-game:bevy`** — `WeftPerfReport.recordEngineStats(BevyFrameStats)` feeds the engine's
  window average into the app-wide report as a `Sampled` value, leaving `worstFrameAvailable` false
  because the runtime reports averages at 2 Hz.
- **`skills/weft-performance` and `docs/architecture/performance.md`** — how to audit a startup for a
  main-thread burst, split it, design the wait, and read a report worst-frame first, with the
  measurable targets.

- **`:weft-rive`** — a new capability leaf that plays a Rive animation from one Compose contract.
  `WeftRiveSource.Bytes` carries the `.riv` document, `rememberWeftRiveState` builds the
  `WeftRiveController` that owns `state`, `isPlaying`, `play`/`pause`/`reset`, the five data-binding
  writes (`setNumber`, `setBoolean`, `setString`, `setEnum`, `fireTrigger`), and `numberFlow` for
  reading a value back, and `WeftRive` draws the artboard with `WeftRiveFit`, `WeftRiveAlignment`,
  `WeftRiveTouch`, and a Compose `overlay` slot that composes on top of it. A write made before the
  surface attaches is held in a bounded queue and flushed when the runtime can accept it.
  Android renders through `app.rive:rive-android:11.17.2` (a leaf `implementation` dependency, so an
  app adds no coordinate for it and `verifyWeftDependencies` sees no new direct dependency); iOS
  renders through the checked-in `WeftRiveKit` SwiftPM façade over `rive-app/rive-ios 6.32.0`,
  because the current `RiveRuntime` view and data-binding API is Swift-only; the browser renders
  through `@rive-app/canvas 2.59.0` on its own fixed-position DOM canvas, loaded from
  `WeftRiveWebRuntime.scriptUrl` so a missing runtime degrades to `Unsupported` instead of failing a
  page's bundle. Desktop JVM has no official Rive runtime and reports
  `WeftRiveState.Unsupported(reason)`. The leaf ships `docs/architecture/rive.md`,
  `skills/weft-rive`, and `weft-rive/AGENTS.md`, and `:weft-bom` aligns it.

### Changed

- **`:weft-designsystem:montage`, `material3`, `miuix` (contract 28 → 31 members)** — every leaf
  implements `reduceMotion` (from `WeftDesignSystemConfig`), `loadingOverlay`, and the `stateView`
  overload with an icon. Skeletons stop pulsing and indeterminate indicators stop spinning when the app
  reports reduced motion; shapes, layout, and state timing stay the same. This member addition is why
  the release is a minor one.

## [0.11.0] - 2026-12-15 · `weft-bom:2026.12.15`

A minor release: the Bevy engine leaf reaches iOS, so a Compose screen can host the same scene on
both mobile platforms.

### Added

- **`:weft-game:bevy` (iOS Metal surface)** — `weft-game-bevy` now runs the Bevy scene on iOS
  instead of reporting `WeftGameState.Unsupported`. The `iosMain` surface hosts an `MTKView`, hands
  its `UIView` to the crate through a new C ABI (`runtime/include/weft_bevy_ios.h`, bound by
  `runtime/weft_bevy_ios.def` with cinterop), and Bevy presents into the view's `CAMetalLayer`
  through wgpu's Metal backend exactly as it presents into an `ANativeWindow` through Vulkan on
  Android. `runtime/scripts/build-ios.sh` and `./gradlew :weft-game:bevy:buildBevyRustIos` build
  `weft_bevy_runtime.xcframework` for the device and Apple Silicon simulator; the leaf still ships no
  engine binary, so compiling and publishing need no Rust toolchain. Desktop JVM and Web keep
  reporting `Unsupported`.

### Changed

- **`:weft-game:bevy` (runtime layout)** — the crate splits its platform halves
  (`bridge`/`bridge_android`/`bridge_ios`, `app_view`/`app_view_ios`, `asset_io`/`asset_io_ios`,
  `ffi`/`ffi_ios`) around one shared scene, and the `jni` and `ndk-sys` dependencies moved under
  `cfg(target_os = "android")` so an iOS build never compiles them. The runtime version is `0.2.0`
  and the JNI ABI is unchanged.

## [0.10.1] - 2026-12-14 · `weft-bom:2026.12.14`

A patch release focused on real-device iOS 26 Liquid Glass fidelity, Montage component polish, and
Xcode-less simulator reliability.

### Changed

- **`:weft-designsystem:montage` (`WeftGlassBar` on iOS 26+, `#145`)** — replaced the custom
  `UIGlassEffect` capsule bottom bar with Apple's native `UITabBar` inside `WeftGlassKit`,
  preserving `UITabBarItem` identity across recompositions so the inner Liquid Glass selection lens
  glides and morphs smoothly on tap and finger drag, with template icons scaled to 24 pt.
- **`:weft-designsystem:montage` (iOS UIKit interface style sync, `#145`)** — synced
  `overrideUserInterfaceStyle` from `LocalWeftTheme.current.isDark` across `WeftGlassTopBar`,
  `WeftGlassBottomBar`, `WeftGlassButton`, `WeftGlassSheet` (plus nested `WeftThemeProvider`),
  `WeftNativeSegmentedControl`, and `WeftNativeSlider` so in-app light/dark overrides match UIKit
  glass materials even when the host OS uses the opposite appearance.
- **`:weft-designsystem:montage` (segmented control & bottom-sheet scrim, `#145`)** — updated the
  Compose fallback `MontageSegmentedControl` to use `backgroundNormalAlternative` for the track and
  `backgroundElevatedNormal` with a subtle hairline border for the selected segment, and clamped
  `materialDimmer` to `0.52f` alpha when opaque (`>= 0.85f`) in `bottomSheet` so the underlying
  screen stays visible behind the scrim on Android, Desktop, and Web.

### Fixed

- **`demo/iosApp` & `skills/weft-scaffold` (`#144`)** — applied `libs.plugins.compose.multiplatform`
  to `demo/iosApp` and wired `iosSimulatorArm64AggregateResources` into `WeftDemo.app/compose-resources/`
  inside `syncIosSimulatorApp` so Montage fonts and icons load on Xcode-less simulator runs instead
  of throwing `MissingResourceException`. Added `scripts/check_ios_simulator_resources.py` to
  `scripts/verify.sh` and documented both iOS Compose Resources packaging paths in
  `skills/weft-scaffold/SKILL.md`.
- **`scripts/weft.py` (`#145`)** — added `android:theme="@android:style/Theme.Material.Light.NoActionBar"`
  to the scaffolded `androidApp/src/main/AndroidManifest.xml` so edge-to-edge Compose apps do not
  display a legacy native ActionBar.

## [0.10.0] - 2026-12-13 · `weft-bom:2026.12.13`

Audio becomes a capability, the game profile gains the screens around its engine, and a scaffolded
app starts with the checks that keep it honest. All of it is addition: nothing is removed or
renamed, and no call site changes.

`:weft-core` now defines the audio contract the same way it defines maps, the design system, and the
game engine — one engine per runtime, installed through the same duplicate-install check, with a bus
model and a parameterised loop so an engine note follows RPM. The new `:weft-audio:system` leaf
implements it on Android with framework APIs only (`SoundPool`, `MediaPlayer`, `AudioManager` focus)
and reports `WeftAudioState.Unavailable` on iOS, Desktop, and Web instead of a silent stub, so a
shared composition root builds everywhere and only plays where a runtime exists. A game that shipped
silent — grip-zero among them — can add sound without a platform branch in a screen.

`weft-game` gained the screens every game writes alone, in `docs/architecture/game-screens.md`:
stage select with locked states, stars and progress records; the pause and result overlays composed
in `WeftGameView`'s overlay slot; and analog touch controls that track each pointer, with safe-area
placement, handedness, and icon-only shapes.

Two gates arrive with the scaffold. A generated app starts with `.github/workflows/verify.yml`,
which runs `verifyWeftPlugins`, `verifyWeftDependencies`, and `verifyWeftAgents` plus one compile
check for the cheapest selected target, so the rules are enforced from the first push instead of by
habit. And a Compose Resources version guard keeps a Web build on the reader that copies inside the
Kotlin/Wasm runtime: a scaffolded app declares the alias, ships
`scripts/verify_compose_resources.py`, and `verifyWeftDependencies` fails a declaration below
`weft { minimumComposeResourcesVersion }`, so the `wasmExports` blank page of 0.9.1 cannot return
through drift. Pull requests also compile the Apple sources (`verify-apple-compile`) while the full
`verify-apple` link stays opt-in on `main`, so an `expect` without its iOS `actual` fails in minutes
rather than after a merge.

### Added

- **`weft-scaffold` / `scripts/weft.py`** — a scaffolded app now starts with CI. The generator writes
  `.github/workflows/verify.yml` that runs `verifyWeftPlugins`, `verifyWeftDependencies` and
  `verifyWeftAgents`, then one compile check for the cheapest selected target (Desktop JVM, Web Wasm,
  then Android), on `ubuntu-latest` with Temurin 17 for `main` pushes, pull requests, and manual
  dispatch. It also copies the toolkit's Gradle wrapper so the workflow can start Gradle, and
  `WEFT.md` records `ci_workflow:` and `ci_compile:`; `scripts/weft.py verify --project` fails when
  the recorded workflow is missing or no longer runs one of the three gates. Apple compilation stays
  opt-in: an `ios`-only app starts with the gates and no compile step, because Kotlin/Native Apple
  compilation needs a macOS runner.
- **Scaffold: Compose Resources version guard for Web (`#138`)** — a generated project keeps
  `compose-components-resources` on the `compose` version in `gradle/libs.versions.toml` (1.12 or
  newer), declares the alias in the Web shell, and ships `scripts/verify_compose_resources.py`,
  which `python3 scripts/weft.py verify --project <path>` also runs. A scaffolded Web app can no
  longer silently resolve the 1.10 reader whose `wasmExports` dereference blanks every page, and a
  drift fails verification with the versions named instead of at runtime.
- **`verifyWeftDependencies`: Compose Resources floor** — a declared
  `org.jetbrains.compose.components:components-resources` older than
  `weft { minimumComposeResourcesVersion }` (the version the design-system leaves declare, 1.12 by
  default) fails with both versions and the configuration that declares it. `verifyWeftDependencies`
  is still opt-in through `weft { enforceDependencyWhitelist = true }`.
- **`weft-core` / `weft-audio-system`** — audio is installed like the other capabilities. `:weft-core`
  owns `WeftAudioEngine` (one engine per runtime, bus gains, scoped ducking, `suspend`/`resume`),
  `WeftAudioPlugin`, the `WeftAudioBus`/`WeftAudioCue`/`WeftAudioSource` model, the
  `WeftAudioHandle`/`WeftAudioParameters` pair that makes a loop parameterised (an engine note follows
  RPM through `rate`), the honest `WeftAudioPlaybackState`/`WeftAudioState` split, and
  `WeftAudioRecordingEngine` for previews and tests. `:weft-audio:system` implements it on Android with
  `SoundPool` for one-shots and loops, `MediaPlayer` for music, `AudioManager` focus, and
  `ActivityLifecycleCallbacks`; iOS, Desktop, and Web report `WeftAudioState.Unavailable` instead of a
  silent stub. Android apps call `initializeWeftAudio(context)` before building the runtime. Games that
  shipped silent - grip-zero among them - can now add sound without a platform branch in a screen.
  See `docs/architecture/audio.md` and the new `weft-audio` skill.
- **`weft-game` skill / docs** — `docs/architecture/game-screens.md` adds the screens every game needs
  around the engine: stage select (cards, locked state, stars, progress records, the recommended-next
  rule), the pause and result overlays composed inside `WeftGameView`'s overlay slot, and the touch
  controls (analog zones that track every pointer, pressed states from token alphas, safe-area
  placement, handedness, icon-only controls), plus the `Stage`/`StageRecord`/`GameProgress` state
  shape, the versioned result message the engine bridge reports back, and previews for each pattern.
  The `weft-game` skill points at it and at the audio skill.

### Fixed

- **`weft-scaffold` Build-logic settings** — the generated `build-logic/settings.gradle.kts` declared
  its version catalog but no repositories, so the included build could not resolve `kotlin-dsl`'s own
  dependencies (`kotlin-stdlib`, `kotlin-gradle-plugin`, AGP, the Compose Gradle plugin) and every
  Gradle invocation failed before any task, including the scaffolded CI workflow. It now declares
  `google()` and `mavenCentral()`, as the toolkit's own `build-logic` does.

### Changed

- **Web guidance** — on Weft 0.9.1 or newer no hand-written `wasmExports` shim is needed in the Web
  `Main.kt`; an app that still carries one from 0.9.0 can delete it. Recorded in `docs/harness.md`,
  `docs/architecture/dependency-policy.md`, `README.md`, and the `weft-scaffold` skill.

## [0.9.1] - 2026-12-11 · `weft-bom:2026.12.11`

A patch release for two defects, fixed without removing or renaming anything: a Web app that
rendered any Montage screen stayed blank, and a bottom sheet lost what its content held when it
closed (which in turn left Navigation 3 unable to present one). The two additions the fixes need —
`WeftBottomSheet(stateKey=)` and `WeftNavHost(sceneStrategies=)` — are defaulted parameters, and
`WeftSheetSceneStrategy` is a new type, so a `0.9.0` caller compiles unchanged once recompiled; no
call site and no leaf implementation has to change.

### Fixed

- **`weft-designsystem-montage` on Web (Kotlin/Wasm)** — a Web app that rendered any Montage screen
  stayed blank and logged `kotlin.js.JsException: wasmExports is not defined`. Montage reads its
  Pretendard fonts and its vector icons through Compose Resources, and the reader montage-kmp 0.0.13
  brings in (built against Compose 1.10) copies fetched bytes with a `@JsFun` body that dereferences
  `wasmExports.memory.buffer`. The Kotlin 2.5.0 Web glue no longer defines that identifier, so every
  resource read threw and cancelled the composition that asked for it — fonts first, at the theme.
  The leaf now declares Compose Resources at the version the rest of Weft compiles against (1.12),
  whose reader copies inside the Kotlin/Wasm runtime, and Gradle's conflict resolution raises it above
  the one montage-kmp asks for. `scripts/check_wasm_resource_reader.py` fails the build if that
  declaration disappears. Verified by building a Web page against this leaf and loading it in headless
  Chrome over CDP: no uncaught exception, no console error, and Montage text and buttons rendered.
- **`weft-core` / `weft-navigation`** — a `WeftBottomSheet` forgot everything its content held as
  soon as it closed, so a screen that swapped between sheets (filters, then sort, then filters again)
  lost what the reader had entered, and Navigation 3 could not present a sheet at all: `WeftNavHost`
  offered no `sceneStrategies`. `WeftBottomSheet` takes a `stateKey`; with one, the content's
  `rememberSaveable` values are kept in a `SaveableStateHolder` under that key, so closing, reopening
  and swapping sheets keeps each sheet's own values and keeps different sheets apart. `WeftNavHost`
  takes `sceneStrategies` (default: one screen at a time) and `:weft-navigation` ships
  `WeftSheetSceneStrategy`: mark a route with `WeftSheetSceneStrategy.sheet()`, hand the strategy the
  design system's sheet as its chrome, and the route opens as a modal sheet over the screen it was
  pushed from — back pops the sheet, and the navigation entry keeps its saved state and ViewModel
  across dismissal. **Defaulted parameters and one new type: a call site compiles unchanged.** Both
  behaviors are covered by headless composition tests (`WeftBottomSheetStateTest`) and scene tests
  (`WeftSheetSceneStrategyTest`).

## [0.9.0] - 2026-12-10 · `weft-bom:2026.12.10`

A minor release: two additions next to the existing APIs — a slider (`WeftSlider`) and a second
line on the data top bar (`subtitle`) — with one contract member added (`slider`) and one data
member widened (`topBar`), and no removal, rename or signature change, so a 0.8.x caller keeps
compiling.

### Added

- **`weft-core` / `weft-designsystem`** — `WeftSlider(value, onValueChange, valueRange,
  modifier, enabled)` draws one continuous value on a range, with the caller owning the value: every
  move reports a new value and the control draws the one it was given. The range is part of the
  contract because a platform's own control needs its bounds before it can draw a position, and a
  value outside it is drawn at the nearest end rather than rejected — the platform sliders pin their
  value the same way. An empty or reversed range is a screen-design error and fails in `:weft-core`
  before a leaf is reached. v1 has no steps: a discrete slider is a second shape, and iOS 26's tick
  configuration for it is a type that exists only in that system. Montage, Material 3 and MIUIX each
  draw it, and every leaf reports a `ProgressBarRangeInfo` to accessibility services. **Contract
  addition: minor (0.9.0).**
- **`weft-designsystem-montage`** — on iOS 26 and newer the slider is the system's `UISlider`, built
  in `iosMain`: its two iOS 26 properties (`sliderStyle`, `trackConfiguration`) are both optional for
  a continuous slider, so nothing here names an iOS 26 symbol and the knob's glass arrives with the
  recompile instead of through the `WeftGlassKit` façade. The gate is the system version (iOS 26 and
  newer); iOS 16 to 25, Android, Desktop and Web keep Montage's own 4 dp track and 20 dp thumb, which
  is what the system's pre-glass shape is not. The control is created once per composition and
  reports each move through a value-changed action; writing its value never sends one.
- **`weft-core` / `weft-designsystem`** — the data `WeftTopBar` takes a `subtitle: String? = null`: a
  second line under the title at the caption size in the supporting colour, one line with an
  ellipsis, and the bar grows by that line to fit it. The line is plain text rather than a slot or
  annotated text because the platform draws it as its own label — a second `UILabel` on the iOS
  glass bar — so a composable cannot cross that boundary, and one line is what a system navigation
  bar keeps. A blank subtitle is rejected in `:weft-core`, because the height rule reads whether a
  subtitle is present and a whitespace-only line would be neither shape. Pass `null` (the default)
  for the single-line bar a 0.8.x caller already has. **Contract change: minor (0.9.0), source
  compatible and binary incompatible** — the added parameter widens the data `topBar` member and
  every implementation of it.
- **`weft-designsystem-montage`** — a bar with a subtitle reserves
  `MontageTopBarHeightWithSubtitle` (64 dp) instead of `MontageTopBarHeight` (56 dp), draws the line
  at `caption1Regular` in `labelAlternative`, and merges the two lines into one accessibility
  element (the reader says "Title, subtitle"). On iOS 26 the glass bar reserves the same 64 points through
  `WeftGlassTopBarMetrics.barHeight(subtitle:)`, centres the title and subtitle as one block
  (`titleBlockOriginY`), and draws the line in a `subtitleLabel` that is decoration on the title's
  accessibility label. The 64 dp is a proposal until it is measured on a device; the Compose row
  and the glass bar must always carry the same number.
- **`weft-designsystem-material3`, `weft-designsystem-miuix`** — the data bar draws the subtitle in
  the leaf's own bar: Material 3 stacks it in the `TopAppBar` title slot (`bodyMedium`,
  `onSurfaceVariant`), MIUIX passes its own `subtitle`, and both keep their design system's height
  rather than the 64 dp Montage reserves.
- **demo** — `DemoPage` passes its `subtitle` to the bar instead of drawing it as the body's first
  line, and the `top = 4.dp` padding that made that line read as the bar's second line is gone
  (twelve call sites: ten screens and two `@Preview`s, with no call-site signature change).

## [0.8.0] - 2026-12-10 · `weft-bom:2026.12.9`

A minor release: three additions next to the existing APIs — a top bar menu, a destination badge,
and a segmented control — with one constructor widened (`WeftTopBarItem`, whose `onClick` becomes
nullable) and no removal, rename or signature change, so a 0.7.x caller keeps compiling.

### Added

- **`weft-core` / `weft-designsystem`** — `WeftNavItem` takes a `badge: String? = null`: a short
  mark drawn on the destination's icon for a count the screen already knows ("3", "99+", "N").
  The value is display text rather than a number because the native paths take text — UIKit's
  `badgeValue` is a `String` it draws as given — so the screen keeps any wording, cap, or rounding
  and the bar never parses it. A screen reader announces it with the label: the iOS glass bar sets
  `accessibilityValue`, and the Compose bars set a state description. Material 3 and MIUIX draw the
  mark with their own `Badge` on the item's icon; the Montage Compose bar draws a 16 dp pill in the
  leaf's error colour, and the iOS 26 glass bar draws the same pill in `WeftGlassKit`. **Contract
  change: minor (0.8.0), source compatible and binary incompatible** — the added default widens
  `copy` and `componentN` without breaking a source that builds the item.
- **`weft-core` / `weft-designsystem`** — `WeftSegmentedControl(options, selectedIndex, onSelect,
  modifier, enabled)` draws two to five mutually exclusive titles as one pill, with the caller
  owning the selection: a tap reports its index and the drawn index is the one passed back. The
  options are titles rather than a composable slot because a platform's own control draws one title
  per segment and nothing else (`UISegmentedControl` takes a title or an image, never both). Two to
  five options, none blank, and an in-range index are checked in `:weft-core` before a leaf is
  reached. Montage, Material 3 and MIUIX each draw the pill; every segment is a radio-role
  `selectable` inside a `selectableGroup`. **Contract addition: minor (0.8.0).**
- **`weft-designsystem-montage`** — on iOS 26 and newer the segmented control is the system's
  `UISegmentedControl`, built in `iosMain` rather than in the Swift façade: its header carries no iOS
  26 symbol, so the Liquid Glass arrives with the recompile and there is no strong link to guard
  against. The gate is the system version (iOS 26 and newer); iOS 16 to 25, Android, Desktop and Web
  keep Montage's own pill, because the pre-glass system shape is not Montage's. The control is
  created once per composition and reports a tap through a `UIAction` handler, so its selection
  survives recomposition and the callback stays a Kotlin lambda.
- **`weft-core` / `weft-designsystem`** — a top bar control can open a menu:
  `WeftMenuItem(label, onClick, icon, enabled, destructive, selected)` and
  `WeftTopBarItem(icon, contentDescription, enabled, onClick, menu)`. The overflow a header puts on
  its trailing end is one control whose `menu` is its whole purpose, and a control with both
  `onClick` and `menu` runs its action on a tap and opens the menu on a long press — the shape a
  system bar button has with a primary action and a menu. `onClick` is now nullable and a control
  must carry one or the other. The rows are data because the iOS glass bar hands them to a `UIMenu`:
  unlike an action-sheet or alert row, a menu row draws an image, a destructive colour, a disabled
  state, and a check mark for the current choice. Montage, Material 3 and MIUIX each draw the menu
  from the same values. **Contract change: `WeftTopBarItem`'s constructor gains a parameter and its
  `onClick` becomes nullable (source-compatible, binary-incompatible) — minor (0.8.0).**
- **`weft-designsystem-montage`** — on the iOS 26 glass bar the menu is a `UIMenu` of the control
  that opened it: a `UIControl` returns the rows from
  `contextMenuInteraction(_:configurationForMenuAtLocation:)`, `showsMenuAsPrimaryAction` makes a
  tap open the menu for an overflow, and every row keeps its template icon, its destructive colour
  and its check mark. The menu's material is the system's on iOS 26 without an API to ask for, as
  with the alert; the bar is a `UIView` rather than a `UINavigationBar`, so a `UIBarButtonItem`
  menu is not the route. Android, Desktop, Web and iOS 16 to 25 open a popup of the same rows in the
  leaf's own bar.

## [0.7.0] - 2026-12-10 · `weft-bom:2026.12.8`

A minor release: two contract members (`actionSheet` and `alertDialog`), one enum value
(`WeftButtonVariant.Glass`) and one wrapper (`WeftConfirmDialog`) are additions next to the
existing APIs, with no removal, rename or signature change, so a 0.6.x caller keeps compiling.

### Added

- **`weft-core` / `weft-designsystem`** — `WeftAlertDialog` draws a modal alert with its content as
  data: `WeftAlertActionKind` (`Default`/`Cancel`/`Destructive`),
  `WeftAlertAction(label, onClick, kind, enabled, preferred)`,
  `WeftAlertTextField(value, onValueChange, placeholder, secure)`, and
  `alertDialog(visible, onDismissRequest, title, message, textFields, actions, modifier)`,
  implemented by Montage, Material 3 and MIUIX in this release. `WeftConfirmDialog(visible,
  onDismissRequest, title, confirmLabel, onConfirm, dismissLabel, text, destructive)` is a
  commonMain wrapper for the two-button decision, not a second contract member. The alert is data
  rather than a composable slot because a system alert draws titles, styles and plain fields
  (`UIAlertAction` carries no image at all), so a platform can draw the whole alert from the same
  values; a dialog whose body is arbitrary Compose stays in `WeftDialog`. **Contract addition: minor
  (0.7.0).**
- **`weft-designsystem-montage`** — on iOS the alert is the system's `UIAlertController` in its
  `.alert` style on every supported version, not only iOS 26: what a screen gains is the system
  presentation, its text fields, its Dynamic Type and its VoiceOver order, not a material. iOS 26
  draws that alert with the system glass because the app is recompiled against the SDK;
  `UIAlertController.h` carries no iOS 26 API, so there is nothing to gate. `WeftAlertPresenter` in
  the `WeftGlassKit` façade takes actions one at a time, maps the kind to `UIAlertAction.Style`,
  sets `preferredAction` after the actions are added, and reports every edit of an alert text field
  back to the caller's state. Android, Desktop and Web draw the same content in the leaf's own
  dialog.
- **`weft-core` / `weft-designsystem`** — `WeftButtonVariant.Glass` asks the platform for its own
  glass material for a control that floats over content — a map, a camera preview, a media surface.
  Montage draws it with the system's Liquid Glass button (`UIButton.Configuration.glass()`) on iOS 26
  and newer; iOS 16 to 25, Android, Desktop, Web, Material 3, and MIUIX draw the `Secondary` look, so
  the request never leaves a screen without a button it can press. **Contract addition: minor
  (0.7.0).**
- **`weft-designsystem-montage`** — the glass button is `WeftGlassButtonView` in the `WeftGlassKit`
  façade, laid over `UIKitView(placedAsOverlay = true)` in the box a transparent Compose twin of the
  label reserves, so the material never changes the layout; its label keeps the token's size under
  Dynamic Type up to 1.4x. The demo's map screen draws one `Recenter` control this way and hides it
  while its sheet is expanded, the way Apple's own map removes floating buttons for a grown sheet.
- **`weft-core` / `weft-designsystem`** — `WeftActionSheet` draws a short list of choices for the
  current context, with its rows as data: `WeftActionSheetItem(label, destructive, enabled, onClick)`
  plus `actionSheet(visible, onDismissRequest, title, message, actions, cancelLabel, anchor, modifier)`,
  implemented by Montage, Material 3 and MIUIX. The rows are data rather than a
  composable slot because a system action sheet draws text-only rows (`UIAlertAction` carries no
  image at all), so a platform can draw the whole sheet from the same values. Content, inputs, and
  long forms stay in `WeftBottomSheet`; a two-button decision stays in `WeftDialog`. **Contract
  addition: minor (0.7.0).**
- **`weft-designsystem-montage`** — on iOS the action sheet is the system's `UIAlertController` on
  every supported version, not only iOS 26: what a screen gains is the system presentation, not a
  material. `WeftActionSheetPresenter` in the `WeftGlassKit` façade takes the rows one at a time,
  maps `destructive` to `UIAlertAction.Style.destructive` and `enabled` to `isEnabled`, and points a
  popover at the caller's `anchor` — the window rectangle a control reports through
  `Modifier.onGloballyPositioned { it.boundsInWindow() }`. Android, Desktop and Web draw the same rows
  in the leaf's own modal sheet, with the cancel row last.

### Changed

- **`weft-designsystem-montage`** — on iOS 26 the glass bottom bar is the system's floating capsule
  instead of a full-width strip: a 62 pt pill, centred and 21 pt above the window's bottom edge, as
  wide as its two to five destinations ask for and never closer than 21 pt to a side edge, with
  every 54 pt destination inset 4 pt inside it. The bar therefore reserves its own height rather
  than the Compose bar's 56 dp, reported to Kotlin by the façade's `heightWithBottomInset:` so the
  capsule, its gap and the reserved box stay one calculation. The Compose bar on iOS 16 to 25 and on
  every other platform is unchanged, and the `bottomNavigation` contract and its two-to-five-item
  rule are unchanged: patch release.
- **`weft-designsystem-montage`** — on iOS the action sheet's shape and cancel row are the system's.
  With an `anchor` the sheet is a popover and **UIKit does not draw the cancel row**, because a tap
  anywhere outside the popover runs the cancel handler; without an anchor the system draws a centred
  sheet that keeps the row, and on iOS 26 that sheet is centred on the screen instead of sliding up
  from the bottom edge. Choosing an action reports only that action; the cancel row and a tap outside
  a popover report `onDismissRequest` exactly once, and setting `visible = false` reports nothing.
  The Compose sheet is what Android, Desktop, Web and an iOS composition that is not in a window yet
  draw.

- **`weft-designsystem-montage`** — on iOS the alert cannot be dismissed without answering it.
  Tapping outside a system alert does nothing, so `onDismissRequest` is **never called there** and a
  cancel action is the way out; `WeftConfirmDialog` wires its cancel action to `onDismissRequest` so
  a screen that only reads the dismissal behaves the same on both paths. Choosing an action reports
  only that action, and setting `visible = false` reports nothing. `WeftDialog` is unchanged: it is
  still the dialog whose body is a composable slot, on every platform.

## [0.6.0] - 2026-12-09 · `weft-bom:2026.12.7`

A minor release: the data top bar and the iOS 26 page sheet are additions next to the existing
APIs, so a 0.5.x caller keeps compiling. The 0.6.0 `weft-billing` and `weft-biometrics` artifacts
also carry the published SwiftPM reference fix that `0.5.1` shipped broken.

### Added

- **`weft-core` / `weft-designsystem`** — `WeftDesignSystem.topBar` gains a data member next to the
  slot version: `WeftTopBarItem(icon, contentDescription, enabled, onClick)` plus
  `topBar(title, leading, actions, modifier)`, implemented by Montage, Material 3 and MIUIX in this
  release. A platform can now draw the whole bar itself, and a screen that needs an arbitrary
  composable in the bar keeps the slot version. **Contract addition: minor (0.6.0).**
- **`weft-designsystem-montage`** — on iOS 26 the data top bar is drawn as the system glass
  material: `WeftGlassTopBarView` in the `WeftGlassKit` façade sits behind
  `UIKitView(placedAsOverlay = true)` and draws the title, 44 pt control targets, tinted template
  icons and accessibility elements, under a Compose gradient that stands in for the scroll edge
  effect a `UIScrollView` would drive. iOS 16 to 25, Android, Desktop and Web draw the same bar as
  the Compose row from the same items.
- **`weft-designsystem-montage`** — on iOS 26 `WeftBottomSheet` presents the sheet as a
  `UISheetPresentationController` page sheet: its content runs in a nested `ComposeUIViewController`
  that the runtime and theme are re-provided into, and the height that scene measures drives one
  custom detent (the sheet opens at half the screen until the first measure). The
  `WeftGlassSheetPresenter` façade reports the grabber's and a swipe's dismissals back through
  `onDismissRequest`, and reports the keyboard's overlap in points without moving the content.

### Changed

- **`weft-designsystem-montage`** — on iOS 26 the bottom sheet is a system page sheet: it spans the
  window width, its material and dismissal animation are UIKit's, and the user dismisses it with the
  grabber or a downward swipe. **A tap outside the sheet no longer dismisses it**: a page sheet has
  no public tap-outside dismissal, so a screen that must keep one stays on the Compose sheet, and
  the Montage leaf rolls the native path back with one line in its `WeftGlassSheet` iOS actual. iOS
  16 to 25, and every other platform, keep today's Compose sheet unchanged.
- **`weft-designsystem-montage`** — the Montage scaffold is edge to edge at the top as well as the
  bottom: `WeftTopBar` spans the window's top edge with the status-bar inset inside its material, and
  `WeftScaffold` hands the content the measured bar height as top padding while the content subtree
  sees the top inset as consumed. A screen that applies `innerPadding` to its root still starts below
  the bar; a list that takes it as content padding scrolls behind it; a scaffold without a top bar
  keeps the whole inset. No contract change.

### Fixed

- **`weft-media`** — a host that owns its window through `UIApplicationDelegate` and never adopts
  scenes has no scene to find a key window in, so the picker and the camera reported
  `Failed(NotConfigured)`. The presenter now answers from the deprecated app-level key window last;
  a scene-based host still answers first, so the 0.5.1 scene fix is unchanged. (#102)
- **`weft-live`** — a rejected `start`/`update`/`end` call reported its failure ahead of an accepted
  operation the caller had made earlier, because the validation path called `deliver` outside the
  queue. The rejection now runs through the same tail chain. (#99)
- **`weft-bevy`** — the runtime crate now declares `bevy_gltf` and builds an `rlib`, so the Car Kit
  scene the leaf promotes (`car/sedan.glb`, `road/tile_*.gltf`) compiles and the desktop host and
  `cargo test --lib` link the same code. (#100)
- **`weft-billing` / `weft-biometrics`** — the published `swiftpm-metadata.json` named the release
  runner's absolute path (`/Users/runner/work/Weft/Weft/weft-billing/iosInterop/WeftBillingKit`) as
  a local Swift package, so a remote Maven consumer could not link `WeftBillingKit` or
  `WeftBiometricsKit` on iOS; the same regression shipped in `0.5.1`. Each leaf now declares
  `https://github.com/run-spot/Weft.git` at the release tag whenever `VERSION_NAME` is not a
  `-SNAPSHOT`, the switch `:weft-live` and `:weft-designsystem:montage` already use, and
  `scripts/verify.sh` fails a module that would publish a build-machine path, a product missing from
  the root `Package.swift` catalog, or a catalog target path that does not exist.

## [0.5.1] - 2026-12-09 · `weft-bom:2026.12.6`

### Added

- **`skills/weft-product-research`** — a research skill that runs before a screen prescription: the
  six-field frame, the domain tuple, the statutes and regulator guidance that apply with their
  enforcement dates, a six-level evidence grade, a competitor benchmark route (store listings,
  reviews, official terms, UI archives), an obligation register, and the mapping of each obligation
  onto a named screen section. It hands the section map to `weft-korean-ui` and does not choose
  components. `./scripts/verify.sh` now checks its frontmatter and its research contract, and the
  README skill map and the App Builder plugin route to it. (#91)
- **`weft-designsystem`** — on iOS 26 the Montage bottom bar is drawn as the system glass material:
  a `WeftGlassKit` SwiftPM façade (`UIGlassEffect(style: .regular, isInteractive)`, item controls
  with selected/disabled tints and accessibility traits) behind `WeftGlassBottomBar`, so Kotlin
  never references an iOS 26 symbol and a launch on 16–18 cannot strong-link it. The bar is placed
  with `UIKitView(placedAsOverlay = true)` and `scaffold` keeps content clear of the measured bar
  height while leaving a screen's own bar at zero gap. Android, Desktop and Web keep today's bar.
  (#92)
- **Verification tooling** — `scripts/check_wasm_js_expressions.py` reads every `js("…")` literal in
  the Kotlin sources and fails when a snippet is a statement rather than an expression, which
  Kotlin/Wasm would embed as an invalid arrow-function body; `./scripts/verify.sh` runs it first, so
  the Linux `verify` job catches the next such call before any Gradle work. It is stdlib-only and
  reports how many interpolated snippets it skipped.

### Fixed

- **`weft-media`** — an iOS picker session no longer stays in `Processing` forever when one item
  never calls back (an iCloud-only photo): the shared `WeftPickerPayloadCollector` completes exactly
  once, ignores duplicate and late responses, and the launcher expires the wait after 30 s with
  `Failed(CouldNotDecode)` naming the item and the wait. The picker is presented from the scene's key
  window instead of the deprecated `UIApplication.keyWindow`. On Android, a requested count above
  `MediaStore.getPickImagesMaxLimit()` is clamped before the contract is created, so the raw
  `IllegalArgumentException` no longer surfaces as `failure.message`. (#93)
- **Web (`*-wasm-js`)** — the `js("…")` snippets in `weft-push`, `weft-share`, `weft-analytics` and
  `weft-game-unity` were statements; Kotlin/Wasm embeds them as `() => <snippet>`, so webpack
  rejected the whole browser bundle of any app linking them. All 21 are now expressions or blocks.
  This affected the published artifacts 0.3.0–0.5.0. (#94)

### Changed

- Nothing that changes a public signature: `0.5.1` is a patch on top of `0.5.0`.

## [0.5.0] - 2026-12-09 · `weft-bom:2026.12.5`

### Added

- **`weft-media`** (new coordinate) — one contract for the system photo picker, the camera, and a
  single aspect-preserving, scale-down-only image transform (`WeftPhotoPickerRequest`,
  `WeftCameraRequest`, `WeftImageTransform`, `rememberWeftPhotoPicker`, `rememberWeftCamera`).
  Android picks through `PickVisualMedia` and captures through `TakePicture` with the module's own
  `FileProvider` (`${applicationId}.weft.media.capture`); iOS uses `PHPickerViewController` and
  `UIImagePickerController`; Desktop implements resize and encode with ImageIO and reports the
  pickers as `Unsupported`; the Web reports every launcher as `Unsupported`.
- **`weft-biometrics`** (new coordinate) — `BiometricPrompt` on Android and `LAContext` on iOS
  through the new `WeftBiometricsKit` Swift product, a capability query, a prompt request with a
  17-reason failure taxonomy, and a `SecureStore` backed by the Android Keystore (AES-GCM) and the
  iOS Keychain (`WhenUnlockedThisDeviceOnly`). The iOS minimum deployment target for this module is
  16.1.
- **`weft-share`** (new coordinate) — the system share sheet (`rememberWeftShareSheet`,
  `WeftShareLauncher`, `WeftShareRequest`/`WeftShareContent`/`WeftShareResult`) and the
  `URI → NavKey` deep-link bridge (`WeftLink`, `WeftLinkPattern`, `WeftDeepLinkResolver`,
  `WeftDeepLinkHandler`, and the per-platform intake helpers). The module holds its own
  `FileProvider` (`${applicationId}.weft.share`, declared as `WeftShareFileProvider`) so it can
  share an app with `weft-media`'s provider.
- **`weft-analytics`** (new coordinate) — one `AnalyticsPlugin` (`track`, `screen`, `identify`,
  `setUserProperties`, `record`, `setCrashKeys`, `breadcrumb`, `setConsent`, `flush`) with the Google
  Analytics 4 collection limits applied once before fan-out, a consent state machine with a
  memory-only buffer, adapter isolation, `WeftTrackScreen`/`WeftNavScreenTracker` screen tracking,
  and a crash sentinel that reports the previous run's fatal exit without installing the platform's
  uncaught-exception handler.
- **`weft-navigation`** — `backStack: StateFlow<List<NavKey>>`, `attached: StateFlow<Boolean>`,
  `publishBackStack(routes)`, and `awaitAttached(timeoutMillis = 5_000)`. No existing signature
  changed and `currentRoute` stays Compose state.
- **`weft-navigation`** — the route interceptor surface: `WeftNavInterceptor`,
  `WeftNavInterception` (`Allow`/`Redirect`/`Refuse`), `WeftNavOrigin`
  (`Feature`/`DeepLink`/`Push`/`Host`), `WeftNavRefusal` (`Refused`/`Redirected`), an
  interceptor-list constructor, `origin` overloads of `push`/`replaceAll`/`replaceCurrent`, and
  `lastRefusal` as observable state.
- **`weft-navigation`** — a value can come back with a pop (G3): `WeftNavResult` (`Value`,
  `Cancelled`, `TimedOut`, `Failed`), `WeftNavResultRegistry` (`newToken`, `await` with or without a
  timeout, `deliver`, `cancel`, `cancelAll`), `WeftNavController.popWithResult(registry, token,
  value)`, and `rememberWeftNavResult(…, cancelOnDispose = false)`. A token is single-shot, delivery
  happens before the pop so a stale token cannot pop a screen, and a token never survives process
  death — a restored screen receives `Cancelled` instead of waiting forever.
- **`weft-login`** — `LoginStorageAvailability` (`Available`/`Locked`/`Unsupported`),
  `StatefulLoginStorage` (adds `availability()`), and `StatefulLoginPlugin` (adds
  `storageAvailability`, `migrateStorage`, `releaseStorage`). The three members live on a
  sub-interface, so `LoginPlugin` keeps its six members.
- **`weft-core` — rich text:** `WeftAnnotatedText(text, role, color, maxLines, overflow, textAlign,
  inlineContent, lineBreak)` draws an `AnnotatedString` with its spans, inline content, and
  line-break policy, and `WeftTextRole.Amount` adds tabular figures for amounts. The six existing
  roles keep their names and order; `Amount` is appended after `Caption`.
- **`weft-core` — screen components:** `WeftListItem` (headline, supporting, leading, trailing,
  chevron, divider, optional click), `WeftChip` (label, selected, enabled, click), `WeftSkeleton`
  (one placeholder primitive sized by the screen), `WeftStateView` (title, body, one or two actions),
  `WeftBottomNavigation` with `WeftNavItem` (two to five destinations, icon and label, caller-owned
  selection), and `WeftPersistentSheet` (a non-modal sheet that stays over a map or a list, collapsed
  at `peekHeight` or expanded, dragged between the two).
- **`skills/weft-korean-ui`** — a prescription skill for structuring a Korean-market app before its
  screens are written, with seven references: home archetypes A–F and their selection criteria,
  component decisions (top bar, primary action, overlay, form, list and state), first-run gates
  (`required_conds`, `skip_conds`, JIT permission coachmark timing, Korean legal consent), Korean
  `AnnotatedString` typography (particles on rendered numbers, tabular figures, inline badges, link
  semantics), a playbook, the source list, and the Weft component mapping with its open gaps. It
  links the house rules in `weft-ui` and `weft-design-spec` instead of repeating them; `scripts/weft.py`
  registers its rule keys, its Step 5 onboarding gate, and the `WEFT_ALLOW_KOREAN` marker exception
  that lets the one reference about Korean text keep Korean examples.
- **`weft-billing` — the purchase button's title text is caller-owned:** `WeftPurchaseButton`
  takes `showPriceInTitle` and `showProductTitle` (both `true` by default, so every existing call
  renders unchanged). The demo billing screen turns the price out of the title and shows the product
  name on its own row, so a product's price appears once. Kotlin default arguments keep this source
  compatible but not binary compatible: a compiled consumer must rebuild.
- **`weft-bom`** — version constraints for the four new modules.

### Changed

- **Toolchain** — Kotlin 2.5.0 (was 2.4.21); Gradle 9.7.0 and AGP 9.3.1 stay as they are. The Koin
  Compiler Plugin moves to 1.3.0-Beta1, the first plugin line that supports Kotlin 2.5.0: 1.2.4 and
  earlier crash the compiler on a `@Module` class (`NoSuchMethodError: IrUtilsKt.hasDefaultValue`)
  and mis-report `singleOf`/`factoryOf`/`scopedOf`/`viewModelOf` definitions. Artifacts published
  from this tree carry Kotlin 2.5.0 metadata, so a consumer still compiling with Kotlin 2.4.x may
  not read them; check the consumer tuple before publishing 0.5.0. The scaffolded version catalog
  and the Naver Maps consumer fixture pin the same tuple.
- **`weft-core`: the `WeftDesignSystem` contract gained six members** — `annotatedText`, `listItem`,
  `chip`, `skeleton`, `stateView`, and `bottomNavigation`. Each is abstract on purpose: a
  design-system module that does not draw the component fails to compile instead of falling back to
  a second provider. Every Weft screen composable added in this release delegates to one of them;
  `WeftPersistentSheet` is composed in `weft-core` from the installed surface. Apps install one of
  the three leaves and implement nothing.
- **`weft-login`: a locked store is no longer reported as signed out.**
  - `initialize` on a store that cannot be read returns `null` with `storageAvailability = Locked`
    instead of letting the read failure escape. A custom `LoginStorage` that is not a
    `StatefulLoginStorage` and throws is reported as `Available` with a `null` session.
  - `AndroidLoginStorage` keeps its session file when decryption fails. A locked store refuses writes
    with `LoginException("storage_locked")`; a store with an invalidated key or unreadable bytes stays
    writable so a fresh sign-in can replace it.
  - `refreshSession` raises `LoginException("storage_locked")` while the store is locked, instead of
    returning `null`.
  - iOS Keychain write and delete failures raise `LoginException` (a subclass of
    `IllegalStateException`, so existing catch blocks still work) with `storage_locked` or
    `storage_failure`.
- **`weft-navigation`** now declares `kotlinx-coroutines-core` as an `api` dependency, because
  `StateFlow` and `suspend awaitAttached` are part of its published contract.
- **`weft-share`** reports what the navigation surface did with a deep link: an interceptor
  `Refuse` becomes `Dropped(Blocked)`, a `Redirect` becomes `Handled` for the route the interceptor
  chose, and every link is applied with `WeftNavOrigin.DeepLink`.
- **`weft-gradle-plugin`** recognizes the analytics contribution and Koin module in its capability
  analysis.
- **The demo app** walks `weft-ads` (ADS), `weft-billing` (PAY), `weft-media` (MEDIA), and
  `weft-biometrics` (BIO) in addition to the earlier screens.
- **The demo app reads like a Korean app** — all twelve screens take one frame (a 48 dp back glyph,
  the subtitle on the title's second line, the screen's one action on the bottom edge, the map at
  52% with its provider folded), one shape per control (`DemoOptionRow`, `DemoSwitchRow`,
  `DemoTextField`, `DemoDestructiveDialog`, `DemoEmptyState`), `DemoFormats` for won amounts, byte
  and pixel sizes, and `HH:mm:ss UTC`, and one sentence per card with the rest behind
  `Show details`. The catalog is five clusters behind a status strip. `demo/` only: no library
  line changed.

### Fixed

- iOS image resize multiplied the requested size by the screen scale, so a 2048 request could store a
  6144×4608 file (`MEDIA-IOS-01`).
- An Android capture lost its pending file when the activity was recreated, reported `Cancelled`, and
  left an orphan in the cache (`MEDIA-AND-01`).
- The `weft-media` and `weft-share` `FileProvider` entries were declared directly under `<manifest>`,
  which failed the consumer's resource linking; both now sit inside `<application>`, and
  `weft-share` uses its own provider class so two modules can share one app.
- A deep link aimed at an attached host with an empty back stack waited forever instead of opening;
  the handler now waits on the host's attach signal instead of polling the stack every 25 ms.
- A refused deep link was reported as `Handled`; it is now `Dropped(Blocked)`.

### Removed

- No public API was removed. `WeftDeepLinkHost.backStackSize()` was removed from an `internal`
  interface, and the deep-link host reports outcomes instead.

### Known limits

- Real-device share sheets, universal links (AASA/`assetlinks.json`), photo pick and camera capture,
  the biometric prompt, and the Keychain round trip are not validated; CI and local runs cover
  compilation, framework links, and unit tests.
- Analytics has no real Firebase project, consent dialog, or `gtag` page behind it; iOS ships no
  Crashlytics adapter (the app supplies `WeftCrashAdapter`), and delivery is fire-and-forget.
- `verify-apple` does not build `weft-ads`, `weft-media`, `weft-biometrics`, `weft-share`, or
  `weft-analytics` until its workflow is patched.
- `weft-login`'s Android exception classifier and iOS `OSStatus` probe mapping are verified on a
  device only; a corrupt store is reported as `Locked` because the public enum has no `Corrupt`
  value.
- `WeftPersistentSheet` moves on a vertical drag anywhere on the sheet, so a scrolling child inside
  it competes for the gesture; a long list inside the sheet needs its own drag handling (v1 limit).
- `WeftBottomNavigation` takes an `ImageVector` per destination because Weft still ships no icon
  set; a screen builds or imports its own vectors. `WeftIcon` is expected to replace that type in a
  later release.
