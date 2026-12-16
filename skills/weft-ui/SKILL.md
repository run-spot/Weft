---
name: weft-ui
description: "Write Weft screen UI: the WeftTheme tokens and Weft* components from :weft-core, the single design-system choice, edge-to-edge window insets on Android and the iOS safe area through WeftScaffold, a scrollable frame for every screen, and preview coverage for every composable. Use whenever you add or change a screen, a feature UI, app theme setup, window-inset or scroll handling, or a preview in a Weft app."
---

# Weft UI

A Weft screen is written against `:weft-core`, never against a design-system library. The installed
design system draws the components, and the screen frame owns the window-inset policy. Follow the
module layout (`core/<capability>`, `feature/<capability>`) from the architecture skill; this skill
covers what goes inside a `@Composable`.

The screen's colour, typography, spacing, and component decisions come from the app's `DESIGN.md`
at the app root. Read it before writing any composable, and if no `DESIGN.md` exists yet, author
it first with [`../weft-design-spec/SKILL.md`](../weft-design-spec/SKILL.md) so screens implement
one recorded visual specification instead of inventing per-screen choices.

## Use one design system

An app installs exactly one Weft design system: `:weft-designsystem:montage` (Montage KMP),
`:weft-designsystem:material3` (Compose Material 3), or `:weft-designsystem:miuix` (MIUIX). When the
choice is unspecified or the user says it does not matter, the design system defaults to Montage
(`:weft-designsystem:montage`). Exactly one design system is allowed: a second leaf or a second
`install(...)` fails `verifyWeftDependencies` and `verifyWeftPlugins`, and the runtime rejects it
with `DuplicateWeftPluginException`. Never import `run.thespot.montage.*`, `androidx.compose.material*`,
`org.jetbrains.compose.material*`, or `top.yukonga.miuix.*` in an app or feature module; only the
`:weft-designsystem:*` leaves may do that. The choice also sets the app's Android floor: Montage
declares `minSdk` 26, while Material 3 and MIUIX run at the Weft convention floor (24), so an app
that selects Montage sets `minSdk = 26` in its Android and KMP Android blocks.

## Read tokens from WeftTheme

`WeftApp(weft)` applies the installed design system's theme, and `WeftThemeProvider(isDarkTheme = ...)`
selects an explicit mode. Both provide the semantic tokens through `LocalWeftTheme`:

```kotlin
val theme = LocalWeftTheme.current
val colors = theme.colors      // primary, onPrimary, background, surface, outline, error, success, ...
val spacing = theme.spacing    // xxs, xs, sm, md, lg, xl, xxl
val shapes = theme.shapes      // small, medium, large, pill
val heading = theme.typography.headline
```

Use the tokens, not literal colours or radii, so the same screen renders correctly with every
design system and in light and dark mode. `WeftTheme` is the token contract; a screen never reads a
provider palette such as `MaterialTheme.colorScheme` or `MiuixTheme.colorScheme`.

## Compose with the Weft components

| Need | Component |
| --- | --- |
| Text | `WeftText(text, role = WeftTextRole.Title/Body/Label/Caption/Headline/Display/Amount, color, maxLines, overflow, textAlign)` |
| Rich text | `WeftAnnotatedText(text: AnnotatedString, role, color, inlineContent, lineBreak)` for spans, inline content, and Korean particles or links |
| Amount | `WeftText(text, role = WeftTextRole.Amount)` for a price, a quantity, or a balance: tabular figures on every leaf, never a hand-set `fontFeatureSettings` |
| Action | `WeftButton(text, onClick, enabled, variant = Primary/Secondary/Text/Glass)`; `Glass` is a request for the platform's own glass material, drawn on iOS 26 and newer and falling back to the `Secondary` look everywhere else |
| Input | `WeftTextField(value, onValueChange, placeholder, enabled, singleLine)` |
| Toggle | `WeftSwitch(checked, onCheckedChange, enabled)` |
| Container | `WeftCard(onClick = ...) { ... }` |
| Top bar | `WeftTopBar(title, navigationIcon, actions)` for a bar the screen composes; `WeftTopBar(title, leading = WeftTopBarItem(...), actions = listOf(...))` when the platform should draw the whole bar — the iOS 26 glass bar takes only that form, and the data form also takes a `subtitle` for the caption line under the title |
| Bar control | `WeftTopBarItem(icon, contentDescription, enabled, onClick, menu)`: a control with `onClick` and `menu` runs its action on a tap and opens the menu on a long press, and one with `menu` alone is the bar's overflow; a row is `WeftMenuItem(label, onClick, icon, enabled, destructive, selected)`, and only a menu row carries an icon |
| Separator | `WeftDivider()` |
| Background | `WeftSurface(color, shape) { ... }` |
| List row | `WeftListItem(headline, supporting, leading, trailing, showsChevron, divider, onClick)`; a static row passes `onClick = null` |
| Choice | `WeftChip(label, selected, onClick, enabled)`; `selected` is also the accessibility state |
| One of two to five | `WeftSegmentedControl(options, selectedIndex, onSelect, enabled)`: titles only, one is always selected, the caller owns the index, and iOS 26 draws the system `UISegmentedControl` in its place |
| Range | `WeftSlider(value, onValueChange, valueRange, enabled)`: continuous only, the caller owns the value, a value outside the range is drawn at the nearest end, and iOS 26 draws the system `UISlider` in its place |
| Loading | `WeftSkeleton(modifier)`; the caller sets size, count, and layout so it matches the loaded content, and nothing is announced to a screen reader; a refresh over drawn content uses `WeftLoadingOverlay(visible, progress, message) { content() }` |
| Empty/error state | `WeftStateView(title, body, icon = WeftIcons.…, actionLabel, onAction, secondaryActionLabel, onSecondaryAction)`; the whole screen's states come from `WeftScreenStateHost(state, skeleton, content)` |
| Bottom navigation | `WeftBottomNavigation(items: List<WeftNavItem>, selectedIndex, onSelect)`; two to five items, and `WeftNavItem(label, icon, enabled, badge)` takes the app's own `ImageVector` and an optional short `badge` ("3", "99+") the screen owns, which the bar draws on the icon and announces with the label |
| Screen frame | `WeftScaffold(topBar, bottomBar, snackbarHost, contentWindowInsets) { innerPadding -> ... }` |
| Modal sheet | `WeftBottomSheet(visible, onDismissRequest) { ... }` |
| Action sheet | `WeftActionSheet(visible, onDismissRequest, actions: List<WeftActionSheetItem>, cancelLabel, title, message, anchor)`; a row is `WeftActionSheetItem(label, destructive, enabled, onClick)` |
| Persistent sheet | `WeftPersistentSheet(expanded, onExpandedChange, peekHeight = 96.dp) { ... }` over a map or a game surface: no scrim and no back interception |
| Dialog | `WeftDialog(visible, onDismissRequest, title, text, confirmButton, dismissButton)` |
| Alert | `WeftAlertDialog(visible, onDismissRequest, actions, title, message, textFields)` for a title, a message, plain fields, and a few actions; `WeftConfirmDialog(visible, onDismissRequest, title, confirmLabel, onConfirm, dismissLabel)` for two buttons |
| Feedback bar | `WeftSnackbarHost(rememberWeftSnackbarState())` + `state.show(...)` |

The rows above are the design-system contract of the published release plus the core-only
`WeftPersistentSheet`. A row, a chip, a skeleton, a state view, a bottom bar, a persistent sheet, rich
text, and the `Amount` role are components, not compositions: build the screen from them instead of
hand-drawing the row's inset and separator, the chip's press state, or a tabular figure.
[`../weft-korean-ui/references/weft-mapping.md`](../weft-korean-ui/references/weft-mapping.md) records
the declared signature and each leaf's current rendering for every one of them, and its §5 lists what
the contract still lacks (a named icon type — `WeftIcons` ships the vectors — a status badge, a
search field, tabs, a FAB).

Spacing, layout, scrolling, and alignment come from Compose foundation (`Column`, `Row`,
`LazyColumn`, `Modifier.verticalScroll`, `Modifier.padding`), which is an approved foundation. If a
component is missing, add it to `:weft-core` and every design-system leaf through a policy change;
do not import a provider component into the screen.

`WeftButtonVariant.Glass` is for one or two controls floating over content - a map, a camera
preview, a media surface - never a bar, a sheet, another glass element, or a list row, and never a
screen's primary call to action. Treat it as a request: iOS 16 to 25 and every non-Apple leaf draw
the `Secondary` look, so a screen must read correctly without the material.

## Overlays and feedback

A sheet, an action sheet, a dialog, and a snackbar are part of the design-system contract, so they
look and behave like the rest of the screen on every leaf and on both platforms.

- **Bottom sheet:** `WeftBottomSheet(visible = ..., onDismissRequest = ...) { ... }` dims the screen,
dismisses on a tap outside, a downward handle drag, or back, and lays its content out above the
bottom safe area. On a wide window (Web, Desktop) the Montage sheet caps its width and centres
instead of stretching edge to edge; do not add a width wrapper of your own around sheet content.
- **Action sheet:** `WeftActionSheet(visible, onDismissRequest, actions, cancelLabel, anchor = ...)`
for a short list of choices: change this, remove that, cancel. Rows are data, not a slot, because a
system action sheet draws text-only rows — an action that needs an icon or a subtitle belongs in a
bottom sheet of `WeftListItem`s, and a two-button decision belongs in a dialog. Pass `anchor` (the
opening control's `Modifier.onGloballyPositioned { it.boundsInWindow() }` rectangle) and iOS shows a
popover pointing at that control with no cancel row, because a tap outside is the cancel; omit it and
iOS shows a centred sheet with the cancel row. Every platform reports a cancel through
`onDismissRequest` exactly once, and choosing a row runs only that row's `onClick`, so a screen closes
the sheet itself by setting `visible = false`.
- **Alert:** `WeftAlertDialog(visible, onDismissRequest, actions = listOf(WeftAlertAction("Cancel", { close() }, WeftAlertActionKind.Cancel), WeftAlertAction("Save", { save() }, preferred = true)), title = ..., message = ..., textFields = listOf(WeftAlertTextField(value, onValueChange, placeholder)))` for a question whose
body is text, plain fields, and a few actions. On iOS with Montage it is the system alert, which
**cannot be dismissed by tapping outside**: a cancel action is the way out, and `onDismissRequest` is
never called there. `WeftConfirmDialog` wires its cancel action to `onDismissRequest`, so a two-button
confirmation written with it behaves the same on both paths. A dialog with an arbitrary Compose body
stays `WeftDialog`.
- **Dialog:** `WeftDialog(visible, onDismissRequest, title, text = ..., confirmButton = { WeftButton(...) }, dismissButton = { WeftButton(variant = WeftButtonVariant.Text) { ... } })`
for a confirmation or a short decision. Pass `content` instead of `text` for a custom body.
- **Snackbar:** keep one `val snackbar = rememberWeftSnackbarState()`, pass
`snackbarHost = { WeftSnackbarHost(snackbar) }` to `WeftScaffold`, and call
`snackbar.show("Saved", actionLabel = "Undo", action = { undo() })` from an event handler.

The scaffold places the snackbar above the bottom bar and applies the bottom safe area
(`navigationBarsPadding`) and the keyboard inset (`imePadding`), so the bar never sits under the
gesture bar or a keyboard. A sheet or dialog opened from a screen keeps its buttons inside the
`innerPadding` of that screen; do not add a second set of insets for them.

```kotlin
val snackbar = rememberWeftSnackbarState()
var confirmDelete by remember { mutableStateOf(false) }

WeftScaffold(snackbarHost = { WeftSnackbarHost(snackbar) }) { innerPadding ->
    Column(Modifier.padding(innerPadding)) {
        WeftButton("Delete drive", onClick = { confirmDelete = true })
    }
}

WeftDialog(
    visible = confirmDelete,
    onDismissRequest = { confirmDelete = false },
    title = "Delete this drive?",
    text = "The recording cannot be restored.",
    confirmButton = {
        WeftButton("Delete", onClick = {
            deleteDrive()
            confirmDelete = false
            snackbar.show("Drive deleted", actionLabel = "Undo", action = { restoreDrive() })
        })
    },
    dismissButton = {
        WeftButton("Cancel", variant = WeftButtonVariant.Text, onClick = { confirmDelete = false })
    },
)
```

## Edge-to-edge and the safe area

A Weft screen is drawn edge-to-edge. It must not place content under the status bar, a display
cutout or notch, the gesture bar, or the iOS home indicator.

On Android, the activity calls `enableEdgeToEdge()` before `setContent`:

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}
```

Render every screen inside `WeftScaffold`. Its `contentWindowInsets` defaults to
`WindowInsets.safeDrawing`, which covers the Android status bar, display cutout, gesture bar, and
the iOS safe area in one value, and it passes the remaining space to the content as `innerPadding`:

```kotlin
WeftScaffold(topBar = { WeftTopBar("Inbox") }) { innerPadding ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding),
        contentPadding = PaddingValues(horizontal = LocalWeftTheme.current.spacing.lg),
    ) {
        items(messages) { message -> MessageRow(message) }
    }
}
```

Rules that keep the safe area intact:

- Apply `innerPadding` to the content root, or pass it to `LazyColumn` as content padding. Do not
  drop it; that is what re-creates the overlap.
- Keep `contentWindowInsets = WindowInsets.safeDrawing` unless a screen has a specific reason, such
  as a full-bleed map or camera preview. A full-bleed surface still places its controls inside the
  padding.
- A bottom bar or floating action that must clear the gesture bar keeps `Modifier.navigationBarsPadding()`.
  A bar passed to a scaffold's `bottomBar` slot now sits on the window's bottom edge, so it needs that
  padding in every leaf; `WeftBottomNavigation` draws the gesture-bar inset itself, so only a bar you
  compose yourself adds it. With such a bar, the content slot receives the bar's measured height as
  `innerPadding` bottom, so the last row reaches the bar and not the gesture area.
- A screen with a keyboard applies `Modifier.imePadding()` to its input area, or to the scroll
  container that holds it, so the keyboard does not cover the field. A snackbar gets the same
  treatment from `WeftScaffold`'s `snackbarHost` slot.
- A nested scroll inside a padded area calls `Modifier.consumeWindowInsets(innerPadding)` so the
  same insets are not applied twice.
- iOS needs no extra code: the same `WindowInsets.safeDrawing` carries the safe area. Do not wrap
  the app in a UIView that adds its own insets.

## Keep every screen scrollable

A screen is finished only when it still scrolls with its content taller than the viewport. Long
text, a returned error, an expanded card, and an open keyboard all grow the content, so the frame
has to absorb that growth. A screen that fits on the empty state and locks up on a real one is a
layout bug, not a content problem.

- **Every screen must remain scrollable when its content or an expanded section grows past the
  viewport height.** Check the tallest state, not the empty one.
- **Never stack a tall or expandable card (a status card, a form, a settings card) in a
  non-scrolling `Column` above a `LazyColumn(Modifier.weight(1f))`.** The siblings above the list
  keep their measured height, the list takes whatever is left, and when a card expands the list is
  squeezed to zero: nothing on the screen scrolls and the cards below the fold are unreachable.
  This is the home-screen layout that breaks the moment its settings card opens.
- **Mixed cards and list: one root `LazyColumn`.** Put each card in its own `item { }` and the rows
  in `items(...)`, so the header cards and the list scroll as one surface.
- **Fixed content or settings: `Column(Modifier.verticalScroll(rememberScrollState()))`.**
- A `LazyColumn(Modifier.weight(1f))` under fixed siblings is acceptable only when those siblings
  are small and can never grow, such as a single-line filter row or a segmented control. If a
  sibling can grow, it belongs inside the scroll container.
- Do not nest scroll containers on the same axis. A `Column` with `Modifier.verticalScroll` does not
  wrap a `LazyColumn`; move the column's content into the list's items instead. A horizontal
  `LazyRow` inside a vertical list is fine.

Mixed cards and a list, with the whole screen scrolling because the cards are items of the one list:

```kotlin
WeftScaffold(topBar = { WeftTopBar("Drive") }) { innerPadding ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .consumeWindowInsets(innerPadding),
        contentPadding = PaddingValues(
            start = LocalWeftTheme.current.spacing.lg,
            end = LocalWeftTheme.current.spacing.lg,
            top = innerPadding.calculateTopPadding() + LocalWeftTheme.current.spacing.md,
            bottom = innerPadding.calculateBottomPadding() + LocalWeftTheme.current.spacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(LocalWeftTheme.current.spacing.md),
    ) {
        item { RecordingCard(recording) }
        item { WeftButton("Start recording", onClick = onStart) }
        item { SettingsCard(settings, expanded = settingsExpanded) }
        items(drives, key = { it.id }) { drive -> DriveRow(drive) }
    }
}
```

Settings or fixed content, with the `Column` itself scrolling:

```kotlin
WeftScaffold(topBar = { WeftTopBar("Settings") }) { innerPadding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(LocalWeftTheme.current.spacing.md),
    ) {
        SettingsCard(settings, expanded = true)
        WeftButton("Save", onClick = onSave)
    }
}
```

## Preview every UI composable

Every concrete `@Composable` in scanned sources needs a `@Preview @Composable` wrapper with
deterministic sample state; `verifyWeftPlugins` fails the build when coverage is missing. A preview
for a screen also supplies a fake `Weft` runtime and an installed design system, so it renders the
real theme:

```kotlin
@Preview
@Composable
private fun InboxScreenPreview() {
    WeftApp(Weft { install(MontageDesignSystem) }) {
        InboxScreen(messages = sampleMessages)
    }
}
```

Preview code never calls the network, reads production credentials, or depends on the clock or the
device. A composable that cannot render in a preview, such as a platform adapter, carries
`@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` with `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` on the
line directly above the function.

## Start up and transition without freezing

A screen that does its work in one burst on the main thread freezes its first frame: opening a
database, decoding thumbnails, building a scene, diffing a page. Split that work with
`WeftFrameBudget` and show the split through one `WeftScreenState`:

```kotlin
val budget = rememberWeftFrameBudget()
LaunchedEffect(Unit) {
    budget.submit("open database", WeftWorkPriority.CriticalForFirstFrame, WeftCostHint.Heavy) { openDb() }
    budget.submit("decode covers", costHint = WeftCostHint.Medium) { decodeCovers() }
}
WeftScreenStateHost(state = state, skeleton = { ListSkeleton() }, content = { TripList(trips) })
```

The budget gives each frame about 6 ms of work and yields to the next frame between batches, so the
screen draws while it initializes. A wait shorter than 300 ms draws nothing; a cold entry shows the
skeleton and a refresh shows the overlay; an error after content keeps the content and goes to a
snackbar. Read [`../weft-performance/SKILL.md`](../weft-performance/SKILL.md) for the scheduling
rules, the state model, and the targets to measure.

## Validate

- `./gradlew verifyWeftPlugins` (runs with `check`) for preview coverage, credential problems, and a
  second design-system installation.
- `./gradlew verifyWeftDependencies` for a direct design-system library, a missing design system, or
  two design-system leaves.
- `python3 scripts/weft.py verify --project <path>` for the generated-project rules.
- Check the screen on an Android device with the status bar and gesture navigation visible, and in
  the iOS simulator, before calling the UI finished.
- Check the tallest state of each screen — an expanded card, a long error message, a full list — on
  a small device in portrait. Scroll to the last element; if the screen does not scroll, the frame
  is wrong even when the empty state looks right.
