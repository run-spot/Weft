# Apple SDK bridges and distribution

“SwiftPM import” can describe three different integration directions. Name the direction in architecture docs and code reviews.

## Three directions

| Integration | Call direction | Meaning | Distribution artifact |
| --- | --- | --- | --- |
| SwiftPM import into KMP | Kotlin iosMain to SwiftPM package APIs | Kotlin/Native imports Clang/Objective-C modules from Swift packages | KMP framework plus Xcode SwiftPM linkage |
| KMP framework through SwiftPM | Swift code to KMP framework | Xcode consumes an XCFramework as a Swift package binary target | XCFramework ZIP, Package.swift, checksum |
| Swift implements a Kotlin contract | Kotlin to Swift implementation | Swift implements or injects an exported Kotlin contract | Kotlin/Native framework and Xcode integration |

These are not interchangeable features. Use the terms import, framework export, and reverse implementation explicitly. Weft app profiles use SwiftPM import for native SDK bridges; reverse implementation is not an app-feature implementation path.

## Recommended bridge boundary

~~~text
commonMain Kotlin contract
          ↑ implementation
iosMain Kotlin adapter
          ↓ Clang/Objective-C API import
SwiftPM package façade
          ↓
native Swift SDK
~~~

- commonMain owns shared meaning, result models, and cancellable suspend APIs.
- androidMain owns Android SDK implementations.
- iosMain translates between the Kotlin contract and the Apple SDK façade, including callbacks, errors, threading, and lifecycle.
- The SwiftPM façade exposes the smallest Objective-C-compatible API surface needed by Kotlin/Native.
- The `:weft-live` ActivityKit façade keeps Swift concurrency and ActivityKit types behind that
  boundary; `iosMain` receives ordinary callbacks and bridges them to cancellable suspend calls.
- Kotlin owns app startup and `UIApplicationDelegate`-level product behavior, including URL callbacks, permission consent, and app policy. An Xcode-required Swift app entry is only a bootstrap/forwarder into Kotlin.
- Implement app screens, state, and business behavior in Kotlin. Do not add SwiftUI app screens; native Swift product code is reserved for Xcode widgets/extensions.

The API may preserve familiar Android behavior and results. Do not expose Context, Activity, Parcelable, or Android lifecycle types through the common API. Document callback semantics, cancellation, errors, and main-thread requirements across platforms.

## SwiftPM import constraints

Kotlin's official documentation labels SwiftPM dependency import into KMP modules as Alpha and names KGP 2.5.0, which the bridge baseline now pins (Gradle 9.7.0 / AGP 9.3.1). Weft has an observed pilot from 2026-11-26 on the earlier KGP 2.4.21 tuple, importing KakaoMapsSDK-SPM 2.12.19. The iOS device and simulator frameworks compiled and linked with a 13.0 deployment minimum; a fresh Xcode simulator consumer build included the SDK resource bundle and its `assets/KakaoMapsSDKBundle.plist`. This establishes local integration on that tuple, not general Kotlin support or release readiness. The test sources compile, but simulator runtime tests are not supported on this Intel host; a published remote Maven consumer and Apple Silicon runtime CI remain release gates.

`:weft-ads` follows the same path with a vendor product rather than a Weft façade: it declares
`swift-package-manager-google-mobile-ads` 13.13.0 and imports the `GoogleMobileAds` Clang module into
`iosMain`, because the SDK's banner and full-screen classes are Objective-C. The module needs no
Swift wrapper, so it adds no product to the root `Package.swift` catalog; the generated linked
package carries the vendor product beside the live and Kakao products and keeps its iOS 16.1 floor.

`:weft-biometrics` keeps a Swift façade for a different reason: `LAContext` is object-oriented and
Objective-C-visible already, but every Keychain call takes CF dictionaries and a completion handler,
which is clearer in Swift than in Kotlin/Native. `weft-biometrics/iosInterop/WeftBiometricsKit`
therefore owns `LAContext` and `SecItem*` behind an Objective-C-compatible bridge, and `iosMain`
receives strings and hexadecimal values only. The façade carries its own Swift tests over a fake
driver, so the Keychain itself is not touched by a test.

This path imports Clang/Objective-C APIs; do not assume all pure Swift APIs become visible to Kotlin. If a required SDK exposes only Swift APIs, create a minimal SwiftPM façade whose public API is Objective-C-compatible, then import that façade into the KMP bridge module. The façade adapts SDK calls only; app behavior remains in Kotlin.

### Which surfaces the system draws on iOS 26

Montage presents ten Weft surfaces through UIKit rather than Compose, and each row below answers the
same question differently: how far Kotlin may go before a symbol that does not exist on iOS 16.1
becomes a launch-time failure. The sections after this table record the evidence for each row.

| Weft surface | What iOS draws | Gate | Owner |
| --- | --- | --- | --- |
| data `WeftTopBar` | the whole bar on `UIGlassEffect`: its title and `subtitle`, 44 pt controls, template icons | iOS 26 and newer | `WeftGlassKit` — `WeftGlassTopBarView` |
| `WeftBottomNavigation` | the system's floating capsule: a 62 pt pill, centred 21 pt above the window's bottom edge | iOS 26 and newer | `WeftGlassKit` — `WeftGlassBar` |
| `WeftNavItem.badge` | the bar's own 16 pt pill on the destination's icon, because the surface is not a `UITabBar` and has no `badgeValue`; the Compose bars draw the same pill on every version | iOS 26 and newer | `WeftGlassKit` — `WeftGlassBarBadgeMetrics` |
| `WeftButtonVariant.Glass` | `UIButton.Configuration.glass()` over the label's reserved box | iOS 26 and newer | `WeftGlassKit` — `WeftGlassButtonView` |
| `WeftSegmentedControl` | the system's `UISegmentedControl`, which the SDK paints in the glass shape | iOS 26 and newer | `iosMain`, no façade |
| `WeftSlider` | the system's `UISlider`, whose knob turns to glass under the finger (arrives with 0.9.0) | iOS 26 and newer | `iosMain`, no façade |
| `WeftBottomSheet` | a `UISheetPresentationController` page sheet | iOS 26 and newer | `WeftGlassKit` — `WeftGlassSheetPresenter` |
| `WeftActionSheet` | `UIAlertController` in `.actionSheet`, a popover when the caller passes an `anchor` | every version from iOS 16.1 | `WeftGlassKit` — `WeftActionSheetPresenter` |
| a `WeftTopBarItem.menu` | a `UIMenu` of the control that opened it | the iOS 26 bar only (the APIs are iOS 14 and newer) | `WeftGlassKit` — `WeftGlassTopBarView` |
| `WeftAlertDialog`, `WeftConfirmDialog` | `UIAlertController` in `.alert`, with its text fields and preferred action | every version from iOS 16.1 | `WeftGlassKit` — `WeftAlertPresenter` |

Six rows are in 0.7.0 — the data top bar, the tab bar capsule, the Glass button, the page sheet, the
action sheet and the alert. Three arrive with 0.8.0: `WeftNavItem.badge`, the `WeftTopBarItem` menu
and `WeftSegmentedControl`. `WeftSlider` follows in 0.9.0, and 0.9.0 also gives the data top bar its
`subtitle` — the same row, one more line inside the same material. The rows describe the design the
release schedule lands in that order, and a reader on 0.7.0 should take the later rows as the plan.

Two rules separate the rows. A class that appears only on iOS 26 — `UIGlassEffect` is the only one
in this set — cannot be named from Kotlin at all, because Kotlin/Native links it strongly and the
app then fails at launch on every older system; such a surface is built in Swift and Kotlin only
asks the façade what it drew. A class that has existed since before the deployment floor can be
created from `iosMain` behind a `NSProcessInfo` version check, which is why the segmented control and
the slider need no Swift at all: their headers carry no iOS 26 symbol, and the glass is what the SDK
paints on a recompiled app.

The gate is a design choice as well as a compile-time one. On every row the pre-glass system shape
is available to an older system, and Montage declines it: a 16-to-25 alert and action sheet are the
system's because the system presentation is the whole gain there, while the bar, the sheet, the
button, the segmented control and the slider keep Compose below iOS 26 because the older system
shape is not Montage's.

### The iOS glass top bar

The data top bar (`WeftTopBarItem` plus the `title, leading, actions` overload) exists because a bar
drawn entirely in Compose cannot put its content inside the material: the glass has to sit above the
Compose canvas, and a canvas that draws the title itself is in the way. `WeftGlassTopBarView` in the
same `WeftGlassKit` package therefore owns the bar's title, its 44 pt control targets, its tinted
template icons and its accessibility elements, and `iosMain` composes that view with
`UIKitView(placedAsOverlay = true)` in the box the Compose twin reserves — the placement every glass
surface here uses.

The scroll edge is the one part UIKit does not draw for Weft. A `UIScrollView` would supply the
edge effect that fades the bar into content scrolling under it, and Compose owns the scroll here, so
a Compose gradient under the material stands in for it. An icon that will not rasterize makes the
whole bar fall back to the Compose row rather than draw a control without a glyph, and the slot
version of `WeftTopBar` never reaches this path at all — a screen that needs an arbitrary composable
in its bar keeps the Compose bar on every platform. `WeftGlassTopBarMetrics` keeps the geometry
UIKit-free so `swift test` runs it on a macOS host, as `WeftGlassBarMetrics` does for the bar below.

A subtitle is the second thing this bar draws that UIKit owns. iOS 26 gives `UINavigationItem` a
`subtitle`, and the glass bar takes that as evidence of the design language rather than as an API it
can call: the bar is a `UIView`, not a navigation bar, so there is no item to set. The line is a
second `UILabel` inside the material, drawn at the caption size in the supporting colour, one line
with `truncatingTail`, and `WeftGlassTopBarMetrics.barHeight(subtitle:)` reserves 64 pt for it — the
same 64 dp the Compose row reserves — with `titleBlockOriginY` centring the two lines as one block.
The two labels are one accessibility element: `titleLabel.accessibilityLabel` becomes "Title, subtitle"
and the subtitle is decoration, because a reader that stops on the second line alone has nothing to
act on.

### The iOS glass bottom bar

`:weft-designsystem:montage` uses the same direction for a platform class rather than a vendor SDK.
`UIGlassEffect` exists only from iOS 26, and the Montage leaf deploys to iOS 16.1, so Kotlin never
names the class: `weft-designsystem/montage/iosInterop/WeftGlassKit` owns a `WeftGlassBar` that is
`UIView` behind an Objective-C-visible surface, tests `#available(iOS 26.0, *)` inside Swift, and
reports `hasGlass == false` where the material does not exist. The Kotlin `iosMain` adapter reads
that flag, draws its Compose bar when it is false, and otherwise composes the façade's view with
`UIKitView(placedAsOverlay = true)`, which is the only placement that lets the material sit above
the Compose canvas and refract the screen behind it. The bar therefore draws its own icons, labels,
taps, and accessibility elements; `WeftBottomNavigation` still owns the items, the selection, and
the two-to-five-item rule. A destination's badge is drawn by the same view — a 16 pt pill anchored
to the icon's top-trailing corner and pulled back inside the item when it would be clipped — and
reaches VoiceOver as the item's accessibility value, so the mark is spoken with the label while the
item keeps its selected and enabled traits. The Compose bar draws the same pill from the leaf's
error colour and carries the badge text as the tab's state description. Like `WeftLiveKit`, the package declares `.iOS("16.1")`, appears in the
root `Package.swift` catalog, and is resolved locally in this repository and by release tag for a
published artifact. `swift test` runs the package's UIKit-free layout tests on the macOS host; the
view itself compiles only for iOS, so the Apple verify job is its first real compile.

On iOS 26 that view is not the Compose bar's strip at all: it is the system's floating capsule. The
pill is 62 pt tall, centred, 21 pt above the window's bottom edge and as wide as its two to five
destinations ask for, never closer than 21 pt to a side edge, with every 54 pt destination inset 4 pt
inside it. The bar therefore reserves the height the capsule and its gap need rather than the Compose
bar's 56 dp, and it asks the façade for that height through `heightWithBottomInset:` so the capsule,
the gap and the reserved box stay one calculation instead of two constants. The numbers are measured
from the system's own tab bar on a portrait iPhone rather than published by Apple: 274 pt wide with
three destinations, 4 pt around a 54 pt item, and a capsule that overlaps the 34 pt home-indicator
inset by 13 pt. A device pass that measures differently changes them in `WeftGlassBarMetrics` and
the layout, the reported height and the tests follow. The contract is untouched — `bottomNavigation`
still owns the items, the selection and the two-to-five-item rule — which is why the change is a
patch release, and the Compose bar on iOS 16 to 25 and on every other platform is unchanged.

### The iOS 26 glass button

`WeftButtonVariant.Glass` reaches the same façade for a single control instead of a container.
Apple's guidance for buttons is to ask UIKit for its own style rather than assemble a
`UIGlassEffect`, so `WeftGlassButtonView` sets `UIButton.Configuration.glass()` and the Kotlin side
never names the material. The button is a request: the `iosMain` adapter reads `hasGlass` and
answers `false` on iOS 16 to 25, where Montage draws its outlined button, and Android, Desktop, and
Web answer `false` from their own actuals.

The one non-obvious part is size. An overlay view is placed into the box Compose measured, and a
button that reported its own intrinsic size would move the controls beside it whenever the label
changed; a floating control inside a `Row` with `weight(1f)` has no width to report anyway. The
adapter therefore draws a transparent twin of the label — same string, style, padding, one line — to
reserve the box, and lays the UIKit button over exactly that box with `placedAsOverlay = true`. The
44 pt minimum height, the 17 pt horizontal padding (16 dp plus a point of slack for the two text
shapers' disagreement), and the Dynamic Type ceiling live in `WeftGlassButtonMetrics`, so `swift
test` covers them on the macOS host.

### The iOS 26 segmented control, built in `iosMain`

`WeftSegmentedControl` is the one system control the Kotlin side creates itself, and the reason is
the absence of an Apple symbol rather than its presence: `UISegmentedControl.h` carries no iOS 26
API at all, so the Liquid Glass is what the SDK paints on a recompiled app and there is nothing to
guard. Kotlin naming `UISegmentedControl` is therefore safe on iOS 16.1 (the class has existed since
iOS 2), unlike `UIGlassEffect`, which is why the hint above applies to 26-only symbols and not to
this control. The system version is still the gate, and it is a design choice: on iOS 16 to 25 the
same control would draw the pre-glass shape, which is not Montage's, so `WeftNativeSegmentedControl`
returns `false` below 26 and the leaf draws its own pill. The version check uses
`NSProcessInfo.isOperatingSystemAtLeastVersion` with a `cValue<NSOperatingSystemVersion>`, the same
shape `weft-webview` uses, because Kotlin/Native has no `@available`.

A tap arrives through a `UIAction` handler added with `addAction:forControlEvents:` (iOS 14 and
newer), so the callback stays a Kotlin lambda: no selector string, no exported Objective-C class,
and no façade in `WeftGlassKit`. The control is created once per composition and re-described from
the update block, because a control rebuilt on every recomposition would drop the tap under the
finger. It sizes itself, so the adapter hands it the 32 dp height the Compose pill reserves and the
width the caller gave the modifier; a screen's content does not move when the two paths swap.

The variant is for one or two controls floating over content, never a bar, a sheet, another glass
element, or a list row: the material belongs to a small control layer above content, and an overlay
per scrolling row would be re-placed every frame.

The Kotlin guide also warns that exporting a KMP module that uses SwiftPM import as a Swift package is not yet supported and may not work. An integration that works inside an app does not prove that the same module can be redistributed as a bridge library.

Before integrating an SDK, validate:

1. The required API is visible through Clang/Objective-C.
2. The package provides binaries for simulator and device targets.
3. Dependency resolution and version pinning are reproducible in CI.
4. The Kotlin adapter preserves cancellation, failure, empty-result, and main-thread behavior.
5. Framework linking and archive builds work on the minimum supported Xcode.

Keep the package dependency, `.swiftpm-locks/default/swiftImport/Package.resolved`, and generated linkage package with the KMP bridge source. Kakao's package contains SDK assets; verify the generated `KakaoMapsSDK-SPM_KakaoMapsSDK-SPM.bundle/assets/KakaoMapsSDKBundle.plist` in the built app. The consuming application depends on the approved Weft bridge artifact, not directly on the vendor SDK package. For Gradle/KMP consumers, verify that the selected Kotlin Gradle Plugin propagates and resolves the bridge's transitive SwiftPM dependency when linking the consumer's native framework.

### The iOS 26 slider

The slider takes the opposite decision from the bottom bar and the button: `WeftSlider` does not
reach the `WeftGlassKit` façade at all. `UISlider.h` adds exactly two iOS 26 properties —
`sliderStyle` (which only chooses a thumbless playback shape) and `trackConfiguration` (ticks, a
neutral value, an enabled sub-range) — and a continuous slider needs neither, so the control can be
created in `iosMain` the way the segmented control is, with no iOS 26 stamp and therefore no strong
link to guard against. The glass is what the SDK paints on a recompiled app: the knob turns to a
glass bead under the finger. The gate is the system version (`NSProcessInfo` against 26.0); iOS 16
to 25 keeps the Compose track, because the pre-glass system shape is not Montage's.

The control is created once per composition so its touches survive recomposition, and each move
arrives through a `UIControlEventValueChanged` `UIAction` handler. Writing `value` from the update
block never sends that event, so a caller that stores the value it is handed cannot hear its own
write as a second move; the holder also remembers the value it last reported so a caller that
rounds or snaps does not fight UIKit for the thumb.

A `steps` value is the one thing that will need the façade: it maps to
`UISliderTrackConfiguration.configuration(numberOfTicks:)`, whose type exists only in iOS 26, so the
Swift side would own the configuration and expose plain numbers to Kotlin.

## The iOS 26 bottom sheet

`:weft-designsystem:montage` also takes the bottom sheet from UIKit on iOS 26: `WeftBottomSheet`
presents a `UISheetPresentationController` page sheet instead of drawing the Compose sheet, so the
system supplies the sheet's material, corner radius, grabber, and dismissal animation. The same
`WeftGlassKit` package owns the presentation in `WeftGlassSheetPresenter`; the Kotlin `iosMain`
adapter asks it for `hasGlass` and, before iOS 26, keeps the Compose sheet rather than changing how
a screen dismisses.

Three constraints shaped the design:

- **The content is a nested Compose scene.** The presenter presents a `ComposeUIViewController` that
  Kotlin created, so the sheet's content is a second composition: it re-provides the runtime and
  theme through `WeftApp`, and the content lambda is read through a state so a screen's
  recomposition reaches it.
- **The detent comes from Kotlin's measurement.** A Compose scene does not update the controller's
  `preferredContentSize`, so the one custom detent is resolved from the height the nested scene
  reports; the sheet opens at half the screen until the first measurement, and content that fills
  the height it is given reaches the maximum detent and must scroll inside the sheet.
- **Tap-outside dismissal is gone.** A page sheet has no public tap-outside dismissal — UIKit owns
  the dimming view — so the grabber and a downward swipe are the only user dismissals, and both
  report through `onDismissRequest`. This is documented on `WeftBottomSheet` and in the Montage
  leaf's `AGENTS.md`; a screen that cannot lose tap-outside stays on the Compose sheet. The native
  path is a build-level choice in the leaf, and one line in `WeftGlassSheet.ios.kt` rolls it back.

The keyboard is reported, not moved: the presenter sends the overlap in points through
`onKeyboardOverlap`, and the adapter leaves the scene alone because the nested composition already
receives Compose's IME insets and a second move would shift a focused field twice. That decision
needs device evidence to change, so a simulator result is not enough to revisit it. As with the bar,
`swift test` covers the UIKit-free metrics on the macOS host while the sheet itself compiles only
for iOS, which makes the `--triple …-simulator` build compile the only local compile of that code.

## The iOS action sheet

`:weft-designsystem:montage` takes the action sheet from UIKit on every supported iOS version, not
only iOS 26: `WeftActionSheet` presents a `UIAlertController` with `preferredStyle: .actionSheet`, so
the sheet's material, dimming, voice-over grouping, destructive colour, and dismissal animation are
the system's. What a screen gains here is the system presentation rather than a material, which is why
there is no `hasGlass` gate to stand in for one — unlike the bar and the sheet, an older iOS loses
nothing by taking this path.

`WeftActionSheetPresenter` in the same `WeftGlassKit` package owns three decisions, and each one is
recorded as arithmetic in `WeftActionSheetMetrics` so `swift test` can pin it on a macOS host:

- **An anchor makes a popover.** The contract's `anchor: Rect?` is the control's window rectangle,
  which a screen takes from `Modifier.onGloballyPositioned { it.boundsInWindow() }`. `iosMain` turns
  those window pixels into points with the Compose density, and the presenter moves them into the
  source view's coordinates and clips them to it. With an anchor the sheet is a popover pointing at
  the control.
- **A popover has no cancel row.** UIKit removes an action with `UIAlertAction.Style.cancel` when it
  presents the sheet as a popover, because a tap anywhere outside runs that handler. The contract
  therefore promises a cancel *outcome*, never a cancel *row*: `onDismissRequest` is called once,
  whether the user tapped the row (centred sheet) or outside the popover.
- **No anchor never means a synthesised anchor on iPhone.** Without an anchor the presenter leaves the
  popover unconfigured, so UIKit draws its centred sheet with the cancel row — on iOS 26 that sheet is
  centred rather than sliding up from the edge. A 1×1 rectangle in the middle of the screen with an
  empty arrow set is the shape that produces a narrow, cancel-less popover instead, so the centre
  rectangle is used on iPad alone, where a popover is the only shape an action sheet has.

The rows cross the bridge one at a time (`resetActions`, then
`appendActionWithLabel:destructive:isEnabled:`) rather than as an array, the way the glass bar takes
its items: an array of `Bool`s arrives as `NSArray<NSNumber *>`, and a row is cheaper to describe than
to unwrap. A chosen action reports only its own handler, so a screen closes the sheet the same way it
does on the Compose path, by setting `visible = false`; the presenter's `didReportDismiss` flag keeps
a cancel from being reported twice, and its `sessionClosed` flag keeps a recomposition from presenting
a second sheet between a choice and the screen's reaction to it.

## The iOS alert

`:weft-designsystem:montage` takes the data alert from UIKit as well, and here the choice is not
gated on iOS 26 at all. `WeftAlertDialog` is `UIAlertController` in its `.alert` style from iOS 16.1
up, because what a screen gains is the system presentation — hardware Return on the preferred
action, the system keyboard and password manager in a text field, Dynamic Type, and a VoiceOver
order it does not have to build — and `UIAlertController` has existed since iOS 8. iOS 26 gives the
alert its glass material automatically once the app is recompiled against the SDK;
`UIAlertController.h` contains no iOS 26 symbol, so there is no capability to ask for and none to
gate.

The system's rules shape the contract rather than being discovered later:

- **The class must not be subclassed and its view hierarchy must not be modified**, so an alert
  cannot host Compose and the alert's data cannot be a composable slot. That is why `WeftDialog`
  keeps its slot body and `WeftAlertDialog` takes `WeftAlertAction` and `WeftAlertTextField`.
- **An alert is dismissed by choosing an action**, not by tapping outside, so `onDismissRequest` is
  never called on this path and a cancel action is the only way out. `WeftConfirmDialog` wires its
  cancel action to `onDismissRequest` for screens that only read the dismissal.
- **A text field is legal only in the alert style**, which is the only style this component
  presents, and repeated `addTextField` calls stack the fields in order. Values travel one way: the
  caller's state is pushed in when the alert is presented and every edit is reported back through
  `editingChanged`, so a recomposition cannot overwrite what somebody is typing.
- **`preferredAction` must be set after the actions are added**, highlights that action instead of
  the cancel one, and makes a hardware Return key fire it.

`WeftAlertPresenter` in `WeftGlassKit` owns the presentation and `WeftAlertPresentation` holds the
`didReportDismiss`/`sessionClosed` pair that keeps one outcome from being reported twice and one
alert from being presented twice; `WeftAlertMetrics` keeps the UIKit-free numbers and layout rules.
The Compose leaves draw the same content in their own dialog, so Android, Desktop, Web, and an iOS
composition that is not in a window yet keep the alert's question.

## The iOS top bar menu

A bar control that carries a `WeftTopBarItem.menu` opens a `UIMenu` on the iOS glass bar, and the
reason is the shape of that bar: `WeftGlassTopBarView` is a `UIView` with a `UIGlassEffect` material
behind its own control views, not a `UINavigationBar` or a `UIToolbar`. There is no
`UIBarButtonItem` in it to give a `menu` to, so the route the toolbar API offers — an item's `menu`
and `showsMenuAsPrimaryAction`, the iOS 26 `hidesSharedBackground`/`sharesBackground` pair, and the
button-to-overlay morph a glass control gets when its menu opens — is not available without
rebuilding the bar as a system bar. What is available is the documented `UIControl` route:

- the control implements `contextMenuInteraction(_:configurationForMenuAtLocation:)`, which is the
  delegate method `UIControl` asks its subclass for, and returns a `UIContextMenuConfiguration` whose
action provider builds the `UIMenu`;
- `isContextMenuInteractionEnabled` turns the interaction on once the control has rows, and
  `showsMenuAsPrimaryAction` makes a tap open the menu for an overflow whose tap *is* the menu (an
  iOS 14 API, so the deployment floor is clear);
- the rows are `UIAction`s. `UIMenuElement` carries `image`, `attributes` and `state`, so a
  `WeftMenuItem` keeps its template icon, its destructive colour, and its check mark — unlike a
  `WeftActionSheetItem` or a `WeftAlertAction`, whose `UIAlertAction` row has no image at all.

`UIMenu.h` has no appearance API at all: iOS 26 presents the menu with the system material because
the app is recompiled against the SDK, exactly as it does for the alert. The only iOS 26 symbols in
that header are reference identifiers (`UIMenuNewItem`, `UIMenuFindPanel`), so there is nothing for
the façade to gate.

Two consequences are worth recording because they are easy to assume otherwise:

- **The button does not morph into the menu.** Apple's glass button behaviour belongs to a control
  that is itself a glass button; this one is a plain `UIControl` inside a bar that carries the
  material, and turning it into a glass button would put glass on glass, which the guidelines
  forbid inside a bar. The menu is the system's; the control's highlight is the bar's own.
- **VoiceOver reaches the menu by the 17.4 API, not by a tap.** A tap opens the menu from iOS 14 on,
  but an assistive-technology activation needs `performPrimaryAction()` (`UIControl`, iOS 17.4).
  That would be a gap on iOS 16.1 to 17.3 — except that this bar only exists on iOS 26 and newer,
  and iOS 16 to 25 keep the Compose row, whose popup a VoiceOver tap opens like any other control.

The bar receives a menu the same way it receives its controls: one call per row
(`appendMenuRowForAction:label:isEnabled:isDestructive:isSelected:image:`), with the icon already
rasterized to a template image by the Kotlin side, and the chosen row reported back as a pair of
indices (control, row).

## Weft Live Activity façade

The live-activity candidate keeps its SwiftPM package at
`weft-live/iosInterop/WeftLiveKit`. The package targets iOS 16.1 and provides:

- `WeftLiveActivityBridge`, an Objective-C-compatible result/callback façade for start, update,
  and end operations;
- `WeftLiveActivityAttributes` and a Codable content snapshot for ActivityKit identity/state;
- a FIFO native-operation chain so a cancelled Kotlin waiter cannot let a later write overtake an
  earlier ActivityKit write; and
- `WeftLiveActivityWidget`, a reusable generic Lock Screen and Dynamic Island presentation with
  accessibility labels and optional progress/timer/ETA rows.

The consuming app must add `NSSupportsLiveActivities`, register the widget in its WidgetBundle,
route the optional deep link, and link the same package into both the app and widget extension.
In-repository builds declare the checked-in package, and release builds declare
`https://github.com/run-spot/Weft.git` at the release tag through the root `Package.swift` catalog,
so Maven consumers resolve a versioned remote source from `swiftpm-metadata.json` instead of a
local build-machine path. `:weft-live` is included in the current BOM and coordinated release
through the enabled release gate.
The generated `KotlinMultiplatformLinkedPackage` umbrella currently links both the live and Kakao
map products, so that combined package has an iOS 16.1 deployment floor even for consumers that
only call the map API. Its generated Kakao SwiftPM wrapper also reports iOS 16.1, while the
`:weft-map:kakaomap` framework build explicitly retains its iOS 13.0 compiler minimum. Therefore
the checked-in combined SwiftPM import path is not an iOS 13 deployment path for map-only clients;
a separate map-only consumer package must be generated and validated before claiming that support.
This source-checkout umbrella constraint is not a change to the published Kakao leaf's target.

## Maven Central and SwiftPM

Publish the Kotlin bridge library to Maven Central as a Weft KMP artifact for Android and KMP Gradle consumers. This Maven artifact does not embed the Swift package source. The official Kotlin guide says the Gradle plugin supplies native machine code for transitive SwiftPM dependencies, but this integration remains Alpha; verify that behavior with the exact KGP version, remote publication, consumer build, and lock-file setup before release. The Kakao pilot's local Xcode fixture does not substitute for a remote Maven consumer. The `weftLiveReleaseEnabled` gate is enabled for the current coordinated release. Every leaf that ships a checked-in Swift package (`:weft-live`, `:weft-billing`, `:weft-biometrics`, `:weft-designsystem:montage`) declares `https://github.com/run-spot/Weft.git` at the release tag whenever `VERSION_NAME` is not a `-SNAPSHOT`, so its published `swiftpm-metadata.json` names the tag instead of the build machine's absolute path; `scripts/check_swiftpm_release_metadata.py` fails a build file that would publish a local package, and the root `Package.swift` catalog must export the product the tag resolves. A separate consumer build still has to validate this distribution path.

SwiftPM consumers need a separate Swift package distribution. A common binary flow publishes an XCFramework ZIP, a Package.swift binary target, checksum, and version tag. Therefore a future bridge library may use one source repository but still needs separate Maven Central and SwiftPM release artifacts.

Do not describe a Maven Central artifact alone as satisfying an Xcode SwiftPM dependency. Validate how the selected Kotlin/Xcode toolchain propagates the bridge's SwiftPM package into consuming builds, and validate transitive SDK linking and archive creation before promising a release.

## References

- [Import Swift packages into KMP modules](https://kotlinlang.org/docs/multiplatform/multiplatform-spm-import.html)
- [Export Kotlin frameworks as Swift packages](https://kotlinlang.org/docs/multiplatform/native-spm.html)
- [Export Kotlin APIs to Swift](https://kotlinlang.org/docs/native-swift-export.html)
- [Publish KMP libraries to Maven Central](https://kotlinlang.org/docs/multiplatform/multiplatform-publish-libraries-to-maven.html)
- [Distribute XCFramework binary targets with SwiftPM](https://developer.apple.com/documentation/xcode/distributing-binary-frameworks-as-swift-packages)
