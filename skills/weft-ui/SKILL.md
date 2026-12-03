---
name: weft-ui
description: "Write Weft screen UI: the WeftTheme tokens and Weft* components from :weft-core, the single design-system choice, edge-to-edge window insets on Android and the iOS safe area through WeftScaffold, and preview coverage for every composable. Use whenever you add or change a screen, a feature UI, app theme setup, window-inset handling, or a preview in a Weft app."
---

# Weft UI

A Weft screen is written against `:weft-core`, never against a design-system library. The installed
design system draws the components, and the screen frame owns the window-inset policy. Follow the
module layout (`core/<capability>`, `feature/<capability>`) from the architecture skill; this skill
covers what goes inside a `@Composable`.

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
| Text | `WeftText(text, role = WeftTextRole.Title/Body/Label/Caption/Headline/Display, color, maxLines, overflow, textAlign)` |
| Action | `WeftButton(text, onClick, enabled, variant = Primary/Secondary/Text)` |
| Input | `WeftTextField(value, onValueChange, placeholder, enabled, singleLine)` |
| Toggle | `WeftSwitch(checked, onCheckedChange, enabled)` |
| Container | `WeftCard(onClick = ...) { ... }` |
| Top bar | `WeftTopBar(title, navigationIcon, actions)` |
| Separator | `WeftDivider()` |
| Background | `WeftSurface(color, shape) { ... }` |
| Screen frame | `WeftScaffold(topBar, bottomBar, snackbarHost, contentWindowInsets) { innerPadding -> ... }` |
| Modal sheet | `WeftBottomSheet(visible, onDismissRequest) { ... }` |
| Dialog | `WeftDialog(visible, onDismissRequest, title, text, confirmButton, dismissButton)` |
| Feedback bar | `WeftSnackbarHost(rememberWeftSnackbarState())` + `state.show(...)` |

Spacing, layout, scrolling, and alignment come from Compose foundation (`Column`, `Row`,
`LazyColumn`, `Modifier.padding`), which is an approved foundation. If a component is missing, add
it to `:weft-core` and every design-system leaf through a policy change; do not import a provider
component into the screen.

## Overlays and feedback

A sheet, a dialog, and a snackbar are part of the design-system contract, so they look and behave
like the rest of the screen on every leaf and on both platforms.

- **Bottom sheet:** `WeftBottomSheet(visible = ..., onDismissRequest = ...) { ... }` dims the screen,
dismisses on a tap outside or back, and lays its content out above the bottom safe area.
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
- A bottom bar or floating action that must clear the gesture bar keeps `Modifier.navigationBarsPadding()`
  when it is not already inside a scaffold slot.
- A screen with a keyboard applies `Modifier.imePadding()` to its input area, or to the scroll
  container that holds it, so the keyboard does not cover the field. A snackbar gets the same
  treatment from `WeftScaffold`'s `snackbarHost` slot.
- A nested scroll inside a padded area calls `Modifier.consumeWindowInsets(innerPadding)` so the
  same insets are not applied twice.
- iOS needs no extra code: the same `WindowInsets.safeDrawing` carries the safe area. Do not wrap
  the app in a UIView that adds its own insets.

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

## Validate

- `./gradlew verifyWeftPlugins` (runs with `check`) for preview coverage, credential problems, and a
  second design-system installation.
- `./gradlew verifyWeftDependencies` for a direct design-system library, a missing design system, or
  two design-system leaves.
- `python3 scripts/weft.py verify --project <path>` for the generated-project rules.
- Check the screen on an Android device with the status bar and gesture navigation visible, and in
  the iOS simulator, before calling the UI finished.
