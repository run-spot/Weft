# Mapping Korean UI patterns onto Weft

Verified against `run-spot/Weft@main` (`eeaf451`, 2026-12-09, after PR #96):
`weft-core/.../designsystem/*`, `weft-designsystem/montage/.../MontageDesignSystem.kt`,
`weft-designsystem/material3/.../Material3DesignSystem.kt`,
`weft-designsystem/miuix/.../MiuixDesignSystem.kt`, `harness/dependency-policy.json`,
`demo/demo-core/.../DemoComponents.kt`. The designsystem package of `:weft-core` last changed at
`63986bc` (PR #80), apart from a comment added in PR #83: PR #74 added `WeftAnnotatedText` and
`WeftTextRole.Amount`, #76 the list row, chip, skeleton and state view, #79 the bottom navigation,
and #80 the persistent sheet. All of them are on `main` and have shipped since `0.5.0`; `0.4.4` and
earlier have none of them. The rest of §1 was verified at `4f50358` and has not changed since,
except the Montage scaffold's bottom-bar handling, which changed at `142718c` (PR #92) and is
recorded in the `WeftScaffold` row and §2.3.

Re-verified at `4abb1eb` (#119, 2026-12-10) for the Liquid Glass round: #105 added the data top bar,
#107 the iOS 26 page sheet, #110 the glass button, #111 the action sheet, #115 the data alert (with
#118's catalog demo), and #119 the floating capsule. The segmented control, the bar menu and the
navigation badge arrived with 0.8.0, and the slider with 0.9.0; their rows below describe those
releases, and a caller on an older release has none of them.

Code samples use English labels because tracked repository text must be English; screen copy on a
Korean product is Korean of the same shape.

## 1. What the contract actually gives you

| Component | Signature (as declared) | Rendering today (Montage leaf) |
| --- | --- | --- |
| `WeftText` | `(text: String, modifier, role, color, maxLines, overflow, textAlign)` | `BasicText`, role → Montage type style, colour defaults to `labelNormal` |
| `WeftButton` | `(text, onClick, modifier, enabled, variant: Primary/Secondary/Text/Glass)` | Montage solid / outlined / text button; `Glass` is the system Liquid Glass button on iOS 26 and newer, the outlined button on every other platform and system version |
| `WeftTextField` | `(value, onValueChange, modifier, placeholder, enabled, singleLine)` | Montage text field, `maxLines` 1 or unbounded |
| `WeftSwitch` | `(checked, onCheckedChange, modifier, enabled)` | drawn with foundation (44×26dp) |
| `WeftSlider` | `(value, onValueChange, valueRange: ClosedFloatingPointRange<Float>, modifier, enabled)` | Montage draws a 4dp track with a 20dp thumb in foundation primitives (Montage publishes no slider) and, **on iOS 26 and newer, draws the system `UISlider` instead**, whose knob turns to glass under the finger; Material 3 draws its own `Slider`, MIUIX its own. Continuous only: no steps, and a value outside the range is drawn at the nearest end |
| `WeftCard` | `(modifier, onClick: (() -> Unit)?, content: ColumnScope.() -> Unit)` | 16dp radius, `backgroundElevatedNormal`, 16dp padding |
| `WeftScaffold` | `(modifier, topBar, bottomBar, snackbarHost, contentWindowInsets, content: (PaddingValues) -> Unit)` | **Montage**: outer `Column` applies the top and side insets; a `bottomBar` sits on the window's bottom edge, **outside the safe area**, and **the content receives `PaddingValues(bottom = bottom bar height)`** (zero without a bar), so the bar carries its own `navigationBarsPadding()` and the content must consume the bottom padding; the content subtree sees the bottom inset as consumed; snackbar host gets `navigationBarsPadding() + imePadding()` when there is no bar, `imePadding()` plus the bar height when there is one. **Material3**: `Scaffold` gives `contentWindowInsets` to the content only and pads the content by the bar height, so bars are unpadded and the app pads them; **MIUIX** passes the same parameter to `MiuixScaffold`, whose internal inset handling is not vendored here (pad the bar, then confirm on a MIUIX build) |
| `WeftTopBar` | `(title, modifier, navigationIcon: (@Composable () -> Unit)?, actions: RowScope.() -> Unit)` | **Montage**: 56dp, surface background, left title `title1Bold`, `maxLines = 1`. **Material3/MIUIX**: their own `TopAppBar`, so their own height and type |
| `WeftTopBar` (data version) / `WeftTopBarItem` | `(title, leading: WeftTopBarItem?, actions: List<WeftTopBarItem>, subtitle: String?, modifier)` / `(icon: ImageVector, contentDescription, enabled, onClick, menu)` | the leaf draws its own bar from values (a Compose row on Android, Desktop, Web and iOS 16 to 25), and **Montage on iOS 26 draws the whole bar in `WeftGlassKit`** — title, 44 pt controls, tinted template icons and accessibility elements inside the material, under a Compose gradient that stands in for the scroll-edge effect; an icon that will not rasterize falls back to the Compose row rather than drop a glyph. `subtitle` is the bar's second line, plain text, one line with an ellipsis, and it makes the bar taller (Montage 56 → 64 dp; the glass bar reserves the same 64 pt and centres the two lines as one block). A blank subtitle is rejected in `:weft-core` and the two lines are one accessibility element ("Title, subtitle") |
| `WeftMenuItem` / `WeftTopBarItem.menu` | `(label, onClick, icon: ImageVector?, enabled, destructive, selected)` / a control that carries `menu` | rows are data: a system menu row draws an image, a destructive colour and a check mark, which a `UIAlertAction` row cannot. A control with `onClick` and `menu` acts on a tap and opens the menu on a long press; `menu` alone is the bar's overflow. Montage draws a popup under the control, and on the iOS 26 glass bar a `UIMenu` of the control |
| `WeftDivider` | `(modifier)` | 1dp `lineNormalNeutral` |
| `WeftSurface` | `(modifier, color, shape, content: @Composable () -> Unit)` | clip to shape (default 16dp) + background |
| `WeftBottomSheet` | `(visible, onDismissRequest, modifier, content: ColumnScope.() -> Unit)` | **Montage**: scrim + outside-tap dismiss, `navigationBarsPadding`, 20dp padding, 20dp top corners, **no `BackHandler`** (system back does not dismiss). **Material3**: `ModalBottomSheet` (back and drag). **MIUIX**: `OverlayBottomSheet` |
| `WeftDialog` | `(visible, onDismissRequest, title, modifier, text, confirmButton, dismissButton, content)` | 20dp radius, width ≤560dp, dismiss then confirm, end-aligned |
| `WeftAlertDialog` / `WeftConfirmDialog` | `(visible, onDismissRequest, actions, modifier, title, message, textFields)` / `(visible, onDismissRequest, title, confirmLabel, onConfirm, dismissLabel, modifier, text, destructive)` | two actions or fewer sit in a row with the cancel first, three or more stack; `preferred` is filled, `Destructive` uses the error colour; on iOS with Montage this is the system alert, where a tap outside does nothing and `onDismissRequest` is never called |
| `WeftSnackbar` / `WeftSnackbarHost` / `rememberWeftSnackbarState` | `state.show(message, actionLabel, duration, action)` | 3 lines max, one action, 4s/10s/indefinite |
| `WeftListItem` | `(headline, modifier, supporting, leading, trailing, showsChevron, divider, onClick)` | Montage's `WantedListCell` at full width: its own 20dp content inset, chevron, separator, and a click that stays `null` (and silent) on a static row; headline is the body role, one line |
| `WeftChip` | `(label, selected, onClick, modifier, enabled)` | Montage's `WantedChip`: solid when selected, outlined when not, and `selected` is also the accessibility state |
| `WeftSegmentedControl` | `(options: List<String>, selectedIndex, onSelect, modifier, enabled)` | Montage draws a 32dp pill of equal segments with the selected one filled (foundation primitives; Montage publishes no segmented control) and, **on iOS 26 and newer, draws the system `UISegmentedControl` instead** in the same Liquid Glass language — the titles, the selection and the tapped index are the contract, and the control keeps the 32dp height the pill reserves. Material 3 draws the pill from `Surface`/`secondaryContainer`; MIUIX from `MiuixSurface`/`surfaceContainerHigh`; every segment is a radio-role `selectable` in a `selectableGroup` |
| `WeftSkeleton` | `(modifier)` | Montage's `WantedSkeletonRectangle` (shimmer included); the caller sets size, count and layout, and nothing is announced to accessibility services |
| `WeftStateView` | `(title, modifier, body, actionLabel, onAction, secondaryActionLabel, onSecondaryAction)` | Montage's `WantedFallbackView`: heading, a description capped at two lines, and one button or two in a row |
| `WeftAnnotatedText` | `(text: AnnotatedString, modifier, role, color, maxLines, overflow, textAlign, inlineContent, lineBreak)` | the leaf's own text primitive with the spans, inline content and line-break policy of the string |
| `WeftTextRole.Amount` | the seventh `WeftTextRole` (ordinal after `Caption`) | body size with `fontFeatureSettings = "tnum"` in every leaf |
| `WeftBottomNavigation` / `WeftNavItem` | `(items: List<WeftNavItem>, selectedIndex, onSelect, modifier)` / `(label, icon: ImageVector, enabled, badge: String?)` | Montage publishes a bottom-app-bar inset but no bar, so the leaf draws 56dp above that inset with one `selectable(role = Role.Tab)` per destination; `require` checks 2..5 items and an in-range index. A `badge` is drawn on the icon (Montage's own 16dp pill in `error`, Material 3's and MIUIX's `Badge`) and reaches a screen reader with the label |
| `WeftPersistentSheet` | `(expanded, onExpandedChange, modifier, peekHeight = 96.dp, content: ColumnScope.() -> Unit)` | the design-system surface in its large shape with a handle; drag between the expanded position and the `peekHeight` band, no scrim, no outside-tap or back dismissal, state reported rather than owned |
| `WeftActionSheet` / `WeftActionSheetItem` | `(visible, onDismissRequest, actions, cancelLabel, modifier, title, message, anchor: Rect?)` / `(label, destructive, enabled, onClick)` | **Montage on iOS**: the system `UIAlertController(.actionSheet)` on 16.1 and newer — with `anchor` a popover pointing at that window rectangle, and UIKit then removes the cancel row because a tap outside is the cancel (`onDismissRequest` still fires once); without `anchor` a centred sheet that keeps the cancel row, centred on the screen on iOS 26 and up rather than slid from the bottom. Rows are text only: `UIAlertAction` carries no image. **Montage elsewhere, Material3, MIUIX**: the leaf's own modal sheet, 52dp rows (title, optional message, actions in order, divider, cancel last), `destructive` in `error`, `enabled = false` blocking taps; `anchor` is ignored |

Tokens: `LocalWeftTheme.current` → `.colors` (`primary`, `surface`, `surfaceVariant`, `onSurfaceVariant`,
`outline`, `error`, `success`, `disabledContainer`, …), `.typography` (`display…caption`),
`.spacing` (`xxs 2, xs 4, sm 8, md 12, lg 16, xl 24, xxl 32`), `.shapes` (`small 4, medium 8,
large 16, pill`).

Not in the contract: tabs, FAB, a named icon type, a status badge, a search field, onboarding
pager, identity verification. The parts a Korean screen used to compose by hand — a list row, a
chip, a skeleton, an empty/error state with an icon, rich text, a numeric role, bottom navigation,
a persistent sheet, the loading overlay, and the one screen-state host — are components now, and §5
keeps only what is still missing. `WeftIcons` ships the basic vectors beside the contract.

## 2. Components and compositions that are correct today

Every snippet below uses only allowed APIs (`androidx.compose.foundation.*`,
`androidx.compose.ui.*`, `run.thespot.weft.core.*`). Each screen-level composable still needs a
`@Preview`.

### 2.1 Deep page header (back + large title + actions)

```kotlin
@Composable
fun DetailHeader(title: String, subtitle: String?, onBack: () -> Unit, onShare: () -> Unit) {
    val theme = LocalWeftTheme.current
    WeftTopBar(
        title = title,
        navigationIcon = {
            // A text button is legal and unambiguous; WeftIcons ships glyphs for the usual ones.
            WeftButton("Back", onClick = onBack, variant = WeftButtonVariant.Text)
        },
        actions = { WeftButton("Share", onClick = onShare, variant = WeftButtonVariant.Text) },
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = theme.spacing.lg, vertical = theme.spacing.md)) {
        subtitle?.let {
            WeftText(it, role = WeftTextRole.Caption, color = theme.colors.onSurfaceVariant)
            Spacer(Modifier.height(theme.spacing.xs))
        }
    }
}
```

If the design wants a 28sp title under the bar (TDS `Top` style), that is content:
`WeftText(title, role = WeftTextRole.Headline)` inside the scrolling column, with the bar carrying
only actions.

### 2.2 Bottom navigation (at most 5)

```kotlin
@Composable
fun AppBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    WeftBottomNavigation(
        items = listOf(
            WeftNavItem(label = "Home", icon = HomeIcon),      // Korean: at most 5 syllables
            WeftNavItem(label = "Search", icon = SearchIcon),
            WeftNavItem(label = "My", icon = MyIcon),
        ),
        selectedIndex = selected,
        onSelect = onSelect,                                  // the caller moves the selection
    )
}
```

The vectors are the app's (§3): `WeftNavItem` takes an `ImageVector`, and `WeftIcons` in `:weft-core`
ships the basic set for it.
Two to five items and an in-range `selectedIndex` are checked inside `:weft-core` before the leaf is
reached, so a one-item or six-item bar throws instead of drawing; more than five destinations is a
top `Tabs` problem, not a sixth tab. The bar draws its own navigation-bar inset — do not wrap it in
`navigationBarsPadding()`.

### 2.3 Sticky CTA and state bar

```kotlin
val theme = LocalWeftTheme.current     // in the screen composable
WeftScaffold(
    topBar = { WeftTopBar("Cart") },
    bottomBar = {
        // Montage already pads the bar slots; Material3 and MIUIX do not, so keep this explicit.
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            // Persistent STATE, not an event: stays until the condition changes.
            if (cart.needsMore) {
                WeftSurface(color = theme.colors.surfaceVariant, shape = theme.shapes.small) {
                    Row(Modifier.fillMaxWidth().padding(theme.spacing.md)) {
                        WeftText("${formatWon(cart.shortfall)} more for free delivery", role = WeftTextRole.Caption)
                    }
                }
            }
            Column(Modifier.padding(theme.spacing.lg)) {
                WeftButton("Place order", onClick = onOrder, enabled = cart.canOrder, modifier = Modifier.fillMaxWidth())
            }
        }
    },
) { inner ->
    LazyColumn(
        modifier = Modifier.fillMaxSize().consumeWindowInsets(inner),
        contentPadding = PaddingValues(
            start = theme.spacing.lg, end = theme.spacing.lg,
            top = inner.calculateTopPadding() + theme.spacing.md,
            bottom = inner.calculateBottomPadding() + theme.spacing.xl,
        ),
    ) { /* items */ }
}
```

With Montage, `inner` carries the bottom bar's measured height and nothing else (the frame applies
the top and side insets itself, and the bar sits on the window edge); with Material3 and MIUIX the
content receives real top and bottom padding too. In every leaf the bar must carry its own
`navigationBarsPadding()` unless it is `WeftBottomNavigation`, which draws the inset itself. Always
apply `inner` so the same screen is portable.

### 2.4 List row (one or two lines, right-aligned amount)

```kotlin
@Composable
fun DriveList(records: List<DriveRecord>, onOpen: (DriveRecord) -> Unit) {
    LazyColumn {
        items(records) { record ->
            WeftListItem(
                headline = record.title,
                supporting = record.date,                       // null for a one-line row
                trailing = { WeftText(record.distance, role = WeftTextRole.Amount) },
                showsChevron = true,                            // only when it opens a route
                divider = true,
                onClick = { onOpen(record) },
            )
        }
    }
}
```

The cell owns what used to drift: its 20dp content inset, the separator, the chevron, and the
click that a static row leaves `null`. So a row goes straight into the page's `LazyColumn` — putting it
inside a `WeftCard` stacks the card's 16dp padding on the row's inset and clips the separator. One
right slot only (an amount, a status, a chevron, or a button), and a static row passes `onClick =
null` so a screen reader does not announce it as tappable. An amount in that slot is
`WeftTextRole.Amount`, which keeps the column's figures tabular.

### 2.5 Chips and segmented control

```kotlin
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(LocalWeftTheme.current.spacing.sm)) {
        labels.forEachIndexed { i, label ->
            WeftChip(label = label, selected = i == selected, onClick = { onSelect(i) })
        }
    }
}
```

`selected` is both the fill and the accessibility state, and the installed leaf draws the press
state (`WantedChip` on Montage), so a screen passes no colour, role or ripple of its own. A chip
selects or clears one value; an action that submits or navigates is a `WeftButton`, never a chip.
A 2–5 segment control that must read as one pill is `WeftSegmentedControl(options, selectedIndex,
onSelect, modifier, enabled)` (§1): the segments are titles, one is always selected, and the caller
owns the index. Chips remain the right answer for a set a screen can leave unset.

### 2.6 Skeleton

```kotlin
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    repeat(3) { WeftSkeleton(Modifier.fillMaxWidth().height(56.dp)) }
}
```

`WeftSkeleton` is one primitive — a rounded rectangle with the leaf's shimmer — and the caller sets
its size, count and layout, so a card's skeleton and a row's skeleton stay the same primitive and
differ only in geometry. Keep the placeholder's shape equal to the loaded row (same heights and
gutters) or the transition jumps, and put the loading sentence in a `WeftText` of the screen's own:
the skeleton announces nothing to a screen reader.

### 2.7 Empty / error state

```kotlin
WeftStateView(
    title = "No drives yet",
    body = "A recorded drive appears here after you finish one.",
    actionLabel = "Record a drive",
    onAction = { startRecording() },
)
```

Title, explanation, and the way out in one order on every leaf. The body truncates after two lines,
so it carries one or two sentences and never a list; at most two actions are drawn, the first is the
primary one, and a state with nothing to do passes `null` for both labels. The component has no
leading icon slot — an asset-led empty state is a composition over `WeftSurface` (a gap, §5).
Large: fills the content area and centres vertically. Medium: used as a section's last item.

### 2.8 Sheet with a text field

```kotlin
WeftBottomSheet(visible = open, onDismissRequest = { open = false }) {
    WeftText("Memo", role = WeftTextRole.Title)
    Spacer(Modifier.height(LocalWeftTheme.current.spacing.md))
    Column(Modifier.imePadding()) {              // the sheet itself sits above the nav inset only
        WeftTextField(value = memo, onValueChange = { memo = it })
    }
    Spacer(Modifier.height(LocalWeftTheme.current.spacing.lg))
    WeftButton("Save", onClick = { save(memo); open = false }, modifier = Modifier.fillMaxWidth())
}
```

On Montage this sheet dismisses on an outside tap only; if the flow needs back to close it, add the
`BackHandler` (policy change) or close the sheet from the screen's own back handling (§5).

### 2.9 Dialog (confirm / destructive)

```kotlin
WeftDialog(
    visible = confirming,
    onDismissRequest = { confirming = false },
    title = "Delete this record?",
    text = "It cannot be restored.",
    dismissButton = { WeftButton("Cancel", onClick = { confirming = false }, variant = WeftButtonVariant.Text) },
    confirmButton = { WeftButton("Delete", onClick = { delete() }, variant = WeftButtonVariant.Primary) },
)
```

`WeftDialog` declares `dismissButton` before `confirmButton` and lays them out end-aligned, so the
confirm sits on the right — the Korean convention. For a destructive confirm, the primary colour is
the design system's; if it is not the error colour, use `variant = Primary` plus a critical label
rather than inventing a colour.

When the body is only a title, a message, plain fields, and two actions, `WeftConfirmDialog` is the
shorter route and behaves the same on iOS, where the system alert has no tap-outside dismissal and
so never calls `onDismissRequest`: the wrapper's cancel action is what reports it.

```kotlin
WeftConfirmDialog(
    visible = confirming,
    onDismissRequest = { confirming = false },
    title = "Remove this provider?",
    text = "The map stops drawing, and saved routes stay.",
    confirmLabel = "Remove",
    onConfirm = { remove(); confirming = false },
    dismissLabel = "Cancel",
    destructive = true,
)
```

### 2.10 Snackbar with undo

```kotlin
val snackbar = rememberWeftSnackbarState()
WeftScaffold(snackbarHost = { WeftSnackbarHost(snackbar) }) { inner -> /* … */ }

onDelete = {
    val removed = delete()
    snackbar.show("Deleted", actionLabel = "Undo", duration = WeftSnackbarDuration.Short) { restore(removed) }
}
```

`show` replaces the current message (no queue): one feedback at a time.

### 2.11 Permission coachmark (first-run gate)

A coachmark is a modal sheet with one primary and one dismiss action — never a screen of its own,
never a copy of the OS dialog. The OS dialog is requested only after the primary action:

```kotlin
var asking by remember { mutableStateOf(false) }

WeftBottomSheet(
    visible = asking,
    onDismissRequest = { asking = false },   // Montage: outside tap only, so give the sheet a dismiss button
) {
    WeftText("Show chargers near you", role = WeftTextRole.Title)
    WeftText(
        "Your location is used only while the app is open. You can turn it off in settings.",
        role = WeftTextRole.Body,
    )
    WeftButton("Allow", onClick = { asking = false; requestLocationPermission() })
    WeftButton("Not now", variant = WeftButtonVariant.Text, onClick = { asking = false })
}
```

`JIT_perm_coachmark_timing` in [onboarding.md](onboarding.md) decides whether this composable is
reached before the first use (`before_first_use`), after the user's action (`on_first_action`), or
only after one refusal (`after_denial_once`). A permanently denied permission skips the coachmark
and opens the app's settings screen instead; permission state and the request itself are platform
calls in the app, not a Weft contract.

## 3. Icons

`androidx.compose.material.icons.*` is forbidden by the dependency policy, and neither Montage nor
`:weft-core` publishes icons. The components take the app's marks rather than supplying them —
`WeftNavItem` needs an `ImageVector` and a `WeftListItem`'s `leading` takes content — so the app
owns this in one place:

- build an `ImageVector` in common code (`ImageVector.Builder().path { … }`) — allowed, it is
  `compose-ui`. `demo/demo-core/.../DemoIcons.kt` is the working example: the three 24dp vectors the
  demo hands to `WeftBottomNavigation`;
- or use a typographic glyph (`→`, `‹`, `×`, `⋯`) inside `WeftText`, which is what several Korean
  apps do for chevrons;
- or ship platform vector resources and load them in the platform source set, with the file in the
  module that owns that platform's resources.

A screen that needs 10 distinct icons has an icon-system problem, not a screen problem: propose
`WeftIcon` (§5) before scattering glyphs.

## 4. Persistent (non-modal) sheet over a map

`WeftBottomSheet` is modal by construction (a scrim is a sibling that consumes taps, and on Montage
there is no back dismissal either). A map screen needs a sheet the map stays interactive behind,
and that is `WeftPersistentSheet`: no scrim, no outside-tap dismissal, no back interception — back
still navigates the screen.

```kotlin
var expanded by remember { mutableStateOf(false) }

Box(Modifier.fillMaxSize()) {
    MapSurface(Modifier.fillMaxSize())                       // full-bleed, own insets
    WeftPersistentSheet(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.align(Alignment.BottomCenter),
        peekHeight = 112.dp,
    ) {
        WeftText("Nearby", role = WeftTextRole.Title)
        WeftText("4 places within 500 m", role = WeftTextRole.Caption)
    }
}
```

The caller owns `expanded`: a released drag reports the mode it settled on and the sheet never
changes it alone. The sheet measures its content and slides by `content height − peekHeight`,
resting either fully open or with the `peekHeight` band above the bottom edge; `peekHeight` includes
the navigation-bar inset, so the 96dp default leaves room for about one line and a two-line summary
wants ~112dp. It occupies only its own bounds, so everything outside it still reaches the map, and
`Modifier.align(Alignment.BottomCenter)` inside the map's `Box` is the whole placement.

Known limits of v1: a vertical drag anywhere on the sheet moves it, so a list long enough to scroll
inside competes with the sheet's own drag; there is no fling velocity and no animation contract
beyond the two resting offsets; and its accessibility actions are expand and collapse only. A screen
that needs a scrolling sheet body keeps the body short or waits for v2 (§5).

## 5. What the contract still lacks

The eight parts a Korean screen used to compose by hand are components now (see §1), so this
section lists only what `:weft-core` still does not give a screen. A proposal is added the way those
eight were: declared in `:weft-core`, implemented in **every** design-system leaf (`montage`,
`material3`, `miuix`), with a test in `weft-core/src/commonTest/.../WeftDesignSystemTest.kt` and a
`@Preview` per new composable (`verifyWeftPlugins` requires it). The contract is append-only: a new
member is a minor release, and no member gets a default implementation.

| Need | Today | What a proposal would add |
| --- | --- | --- |
| An icon set | **`WeftIcons`** — 37 named vectors in `:weft-core` on the 24 dp grid (`material.icons` stays forbidden), and every `WeftNavItem` and row `leading` still takes any `ImageVector` | `WeftIcon` as a named type, with `WeftNavItem(icon: WeftIcon)` once the type lands in 1.x |
| A status badge / pill label | `WeftSurface(shape = pill) + WeftText`; the demo audit found 28 such pills across its screens | `WeftBadge(label, tone)` so a status reads the same on every leaf |
| A segmented control | **`WeftSegmentedControl`** — on `main` since 0.8.0 | — (shipped) |
| A search field | `WeftSurface(shape = pill)` + `WeftTextField` + a leading glyph | `WeftSearchField` once more than one app composes the same clear button |
| A three-line list row | `WeftListItem` headline is one line plus an optional supporting line | a second supporting line or a body slot |
| An icon-led empty state | `WeftStateView` has no leading slot | an `icon`/asset slot on `WeftStateView` |
| A bold tabular figure | one role per text: `Amount` is body size with `tnum`, `Headline` is bold without it | a weight parameter on the role, or a second numeric role |
| Montage's modal sheet on system back | Montage's `bottomSheet` has no `BackHandler`, so back does not close it (Material3's `ModalBottomSheet` and MIUIX's `OverlayBottomSheet` dismiss on back) | a `BackHandler` in the Montage leaf — a contract fix, not a component |
| A persistent sheet with a scrolling child | v1 drags on the whole sheet, so an inner list competes with it, and there is no fling or state object | a nested-scroll rule and a `sheetState` in a v2 |
| An onboarding pager | none | `WeftOnboardingPager` only if a second app needs the same pager; a route per step is correct today |
| A slider with steps | `WeftSlider` is continuous: a value and a range, no ticks | a `steps` argument on `WeftSlider`, drawn from iOS 26's `UISliderTrackConfiguration` behind the Swift façade (the type exists only in that system) |

The test for a contract slot is the one the shipped components passed: two apps writing the same
composition, or a property only the leaf can own — an inset, a height, an accessibility role, a press
state. For a proposal, state the change, the leaf work, the test, and the check
(`./gradlew :weft-core:check`, `verifyWeftDesignSystemLayout`, `verifyWeftDependencies`,
`verifyWeftPlugins`). Do not open a PR from this skill; hand the proposal to the main agent, who owns
repository changes.

## 6. What to say instead of a workaround

| Tempting workaround | Why it is refused | Say instead |
| --- | --- | --- |
| `import androidx.compose.material3.Text` in a feature | Forbidden prefix; fails `verifyWeftDependencies` | `WeftText`, or `WeftAnnotatedText` when the string carries spans |
| Copy Montage's `WantedSolidButton` into the screen | Leaks a provider type; breaks the one-system rule | `WeftButton` |
| `Modifier.background(Color(0xFF…))` for a brand chip | Hard-coded palette, breaks dark mode and other leaves | `theme.colors.*` or a `DESIGN.md`/leaf change |
| A second `install(...)` for a second design system | `DuplicateWeftPluginException` at runtime | one system, always |
| Hide the CTA with `opacity = 0f` while the keyboard opens | TDS explicitly warns against animating opacity/bottom on IME | resize/translate, or `imePadding()` |
| Hand-build a list row, a chip, or a bottom bar | The leaf owns the row's 20dp inset and separator, the chip's press state, and the bar's 56dp above the gesture inset; a copy drifts, and the demo audit counted 35 places to replace | `WeftListItem`, `WeftChip`, `WeftBottomNavigation` |
| Put `WeftListItem` rows inside a `WeftCard` | The card's 16dp padding stacks on the row's 20dp inset and clips its separator | rows straight on the page surface, under a section caption |
| Set `fontFeatureSettings = "tnum"` on one screen's `TextStyle` | A per-screen style is invisible to the next screen and to the other two leaves | `WeftTextRole.Amount` |
