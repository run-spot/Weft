# Mapping Korean UI patterns onto Weft

Verified against `run-spot/Weft@main` (`d3b7172`, 2026-12-08): `weft-core/.../designsystem/*`,
`weft-designsystem/montage/.../MontageDesignSystem.kt`,
`weft-designsystem/material3/.../Material3DesignSystem.kt`,
`weft-designsystem/miuix/.../MiuixDesignSystem.kt`, `harness/dependency-policy.json`,
`demo/demo-core/.../DemoComponents.kt`. `:weft-core` and `:weft-designsystem` are unchanged since
`4f50358`: `0a2c9c4` added only `weft-share` and `d3b7172` only `weft-analytics`, so every symbol
below is the same symbol an earlier draft verified at `4f50358`.

Code samples use English labels because tracked repository text must be English; screen copy on a
Korean product is Korean of the same shape.

## 1. What the contract actually gives you

| Component | Signature (as declared) | Rendering today (Montage leaf) |
| --- | --- | --- |
| `WeftText` | `(text: String, modifier, role, color, maxLines, overflow, textAlign)` | `BasicText`, role → Montage type style, colour defaults to `labelNormal` |
| `WeftButton` | `(text, onClick, modifier, enabled, variant: Primary/Secondary/Text)` | Montage solid / outlined / text button |
| `WeftTextField` | `(value, onValueChange, modifier, placeholder, enabled, singleLine)` | Montage text field, `maxLines` 1 or unbounded |
| `WeftSwitch` | `(checked, onCheckedChange, modifier, enabled)` | drawn with foundation (44×26dp) |
| `WeftCard` | `(modifier, onClick: (() -> Unit)?, content: ColumnScope.() -> Unit)` | 16dp radius, `backgroundElevatedNormal`, 16dp padding |
| `WeftScaffold` | `(modifier, topBar, bottomBar, snackbarHost, contentWindowInsets, content: (PaddingValues) -> Unit)` | **Montage**: outer `Column` applies `contentWindowInsets`, so both bars sit inside the safe area and **content receives `PaddingValues(0.dp)`**; snackbar host gets `navigationBarsPadding() + imePadding()`. **Material3**: `Scaffold` gives `contentWindowInsets` to the content only, so bars are unpadded and the app pads them; **MIUIX** passes the same parameter to `MiuixScaffold`, whose internal inset handling is not vendored here (pad the bar, then confirm on a MIUIX build) |
| `WeftTopBar` | `(title, modifier, navigationIcon: (@Composable () -> Unit)?, actions: RowScope.() -> Unit)` | **Montage**: 56dp, surface background, left title `title1Bold`, `maxLines = 1`. **Material3/MIUIX**: their own `TopAppBar`, so their own height and type |
| `WeftDivider` | `(modifier)` | 1dp `lineNormalNeutral` |
| `WeftSurface` | `(modifier, color, shape, content: @Composable () -> Unit)` | clip to shape (default 16dp) + background |
| `WeftBottomSheet` | `(visible, onDismissRequest, modifier, content: ColumnScope.() -> Unit)` | **Montage**: scrim + outside-tap dismiss, `navigationBarsPadding`, 20dp padding, 20dp top corners, **no `BackHandler`** (system back does not dismiss). **Material3**: `ModalBottomSheet` (back and drag). **MIUIX**: `OverlayBottomSheet` |
| `WeftDialog` | `(visible, onDismissRequest, title, modifier, text, confirmButton, dismissButton, content)` | 20dp radius, width ≤560dp, dismiss then confirm, end-aligned |
| `WeftSnackbar` / `WeftSnackbarHost` / `rememberWeftSnackbarState` | `state.show(message, actionLabel, duration, action)` | 3 lines max, one action, 4s/10s/indefinite |

Tokens: `LocalWeftTheme.current` → `.colors` (`primary`, `surface`, `surfaceVariant`, `onSurfaceVariant`,
`outline`, `error`, `success`, `disabledContainer`, …), `.typography` (`display…caption`),
`.spacing` (`xxs 2, xs 4, sm 8, md 12, lg 16, xl 24, xxl 32`), `.shapes` (`small 4, medium 8,
large 16, pill`).

Not in the contract: bottom navigation, tabs, chip, list row, FAB, icon, skeleton, empty state,
progress, persistent sheet, rich text, numeric role, onboarding pager, identity verification.

## 2. Compositions that are correct today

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
            // No icon set in the contract: a text button is legal and unambiguous.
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
fun WeftBottomBar(items: List<Tab>, selected: Int, onSelect: (Int) -> Unit) {
    val theme = LocalWeftTheme.current
    WeftSurface(modifier = Modifier.fillMaxWidth().navigationBarsPadding(), shape = theme.shapes.small) {
        Row(Modifier.fillMaxWidth().height(56.dp)) {
            items.forEachIndexed { index, tab ->
                val on = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    WeftText(
                        tab.label,                       // Korean: at most 5 syllables
                        role = WeftTextRole.Caption,
                        color = if (on) theme.colors.primary else theme.colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
```

Caveats: `WeftSurface`'s `content` is not a `BoxScope`, so alignment lives inside child composables;
`Modifier.clickable` in a Material-free build may show no ripple — check press feedback on device
and add an `indication` if it feels dead.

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

With Montage, `inner` is zero (the frame applies insets itself and pads the bars); with Material3 and
MIUIX the content receives real padding and the bar needs its own. Always apply `inner` so the same
screen is portable.

### 2.4 List row (1–3 line, right-aligned amount)

```kotlin
@Composable
fun DriveRow(record: DriveRecord, onClick: () -> Unit) {
    val theme = LocalWeftTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = theme.spacing.lg, vertical = theme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            WeftText(record.title, role = WeftTextRole.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            WeftText(record.date, role = WeftTextRole.Caption, color = theme.colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(theme.spacing.md))
        WeftText(record.distance, role = WeftTextRole.Label)   // tabular via the Amount role when it lands
    }
    WeftDivider()
}
```

Rules tied to the tokens: vertical padding `sm/md/lg` = 8/12/16dp; horizontal gutter `lg` = 16dp;
one right slot; chevron only when it pushes a route.

### 2.5 Chips and segmented control

```kotlin
@Composable
fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val theme = LocalWeftTheme.current
    WeftSurface(
        modifier = Modifier
            .clip(theme.shapes.pill)
            .clickable(onClick = onClick),
        color = if (selected) theme.colors.primary else theme.colors.surfaceVariant,
        shape = theme.shapes.pill,
    ) {
        Box(Modifier.padding(horizontal = theme.spacing.md, vertical = theme.spacing.sm)) {
            WeftText(
                label,
                role = WeftTextRole.Label,
                color = if (selected) theme.colors.onPrimary else theme.colors.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(LocalWeftTheme.current.spacing.sm)) {
        labels.forEachIndexed { i, l -> FilterChip(l, i == selected) { onSelect(i) } }
    }
}
```

A segmented control is the same idea with `WeftSurface(shape = shapes.small)` in a `Row`, the
selected segment filled with `surfaceVariant`/`primary` and the label switched to `onPrimary`. If it
appears on three screens, propose `WeftSegmentedControl` instead of copying it.

### 2.6 Skeleton

```kotlin
@Composable
fun RowSkeleton() {
    val theme = LocalWeftTheme.current
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.35f, targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha",
    )
    Row(Modifier.fillMaxWidth().padding(theme.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
        WeftSurface(modifier = Modifier.size(40.dp).alpha(alpha), shape = theme.shapes.pill) {}
        Spacer(Modifier.width(theme.spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(theme.spacing.sm)) {
            WeftSurface(modifier = Modifier.fillMaxWidth(0.6f).height(14.dp).alpha(alpha), shape = theme.shapes.small) {}
            WeftSurface(modifier = Modifier.fillMaxWidth(0.4f).height(12.dp).alpha(alpha), shape = theme.shapes.small) {}
        }
    }
}
```

Keep the skeleton's shape equal to the loaded row (same heights and gutters) or the transition jumps.

### 2.7 Empty / error state

```kotlin
@Composable
fun StateBlock(title: String, body: String, action: String?, onAction: () -> Unit) {
    val theme = LocalWeftTheme.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(theme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(theme.spacing.sm),
    ) {
        WeftText(title, role = WeftTextRole.Title, textAlign = TextAlign.Center)
        WeftText(body, role = WeftTextRole.Caption, color = theme.colors.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(theme.spacing.sm))
            WeftButton(action, onClick = onAction, variant = WeftButtonVariant.Secondary)
        }
    }
}
```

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
`:weft-core` publishes icons. Until `WeftIcon` exists:

- build an `ImageVector` in common code (`ImageVector.Builder().path { … }`) — allowed, it is
  `compose-ui`;
- or use a typographic glyph (`→`, `‹`, `×`, `⋯`) inside `WeftText`, which is what several Korean
  apps do for chevrons;
- or ship platform vector resources and load them in the platform source set, with the file in the
  module that owns that platform's resources.

A screen that needs 10 distinct icons has an icon-system problem, not a screen problem: propose
`WeftIcon` (a small named set in `:weft-core`) before scattering glyphs.

## 4. Persistent (non-modal) sheet over a map

`WeftBottomSheet` is modal by construction (a scrim is a sibling that consumes taps, and on Montage
there is no back dismissal either). A map screen needs a sheet the map stays interactive behind.
Interim composition:

```kotlin
Box(Modifier.fillMaxSize()) {
    MapSurface(Modifier.fillMaxSize())                       // full-bleed, own insets
    WeftSurface(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .offset(y = sheetOffset)                          // 0 = collapsed, negative = expanded
            .draggable(orientation = Orientation.Vertical, state = rememberDraggableState { sheetOffset += it }),
        shape = theme.shapes.large,
    ) {
        Column(Modifier.navigationBarsPadding().padding(theme.spacing.lg)) { /* states */ }
    }
}
```

This is a sketch, not a finished component: it has no velocity snapping, no accessibility action, and
no back handling. The durable answer is `WeftPersistentSheet` (§5) with declared states; the interim
belongs in one private composable with a comment naming the policy change.

## 5. Policy changes to propose

Add to `:weft-core` and implement in **every** design-system leaf (`montage`, `material3`, `miuix`),
plus a test in `weft-core/src/commonTest/.../WeftDesignSystemTest.kt` and a `@Preview` per new
composable (`verifyWeftPlugins` requires it).

```kotlin
// :weft-core — designsystem/WeftComponents.kt
@Composable fun WeftAnnotatedText(
    text: AnnotatedString, modifier: Modifier = Modifier, role: WeftTextRole = WeftTextRole.Body,
    color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip, textAlign: TextAlign? = null,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    lineBreak: LineBreak = LineBreak.Unspecified,
)

@Composable fun WeftListItem(
    headline: String, modifier: Modifier = Modifier, supporting: String? = null,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
    showsChevron: Boolean = false, onClick: (() -> Unit)? = null,
)

@Composable fun WeftChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier)
@Composable fun WeftSegmentedControl(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier)
@Composable fun WeftBottomNavigation(items: List<WeftNavItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier)
@Composable fun WeftStateView(title: String, body: String, actionLabel: String? = null, onAction: () -> Unit = {}, modifier: Modifier = Modifier)
@Composable fun WeftSkeleton(modifier: Modifier = Modifier, shape: Shape? = null)

// A numeric role, so tnum can live in the leaf:
// WeftTextRole { …, Amount } with a `fontFeature: "tnum"` TextStyle per leaf.
```

The one non-composable item: **a `BackHandler` in Montage's `bottomSheet`** so a modal sheet closes
on system back like the Material3 and MIUIX leaves already do. Until then the default leaf's sheet
closes on an outside tap only, and a screen cannot fix that without owning back handling itself.

Why each one earns a contract slot rather than staying app code:

| Proposal | Signal it belongs in core |
| --- | --- |
| `WeftAnnotatedText` | Every Korean screen with a price or a policy link needs it; `BasicText` already accepts the type, so the leaf change is one call |
| `WeftTextRole.Amount` | Tabular figures are a property of the role, not of a screen; `DESIGN.md` cannot fix it from the app side |
| `WeftListItem` | Row density/arrow/right-slot consistency is exactly what a design system is for; three apps will drift otherwise |
| `WeftChip`, `WeftSegmentedControl` | Selection controls appear on most Korean screens and their press states must match the design system |
| `WeftBottomNavigation` | It is the frame of every multi-job app; composing it per app guarantees five different heights |
| `WeftStateView`, `WeftSkeleton` | Empty/loading states are where screens most visibly diverge |
| `WeftPersistentSheet` | Only a component can own sheet states, back handling, and a11y actions |
| Montage sheet `BackHandler` | Dismissal behaviour is a contract property; two of three leaves already have it |

For a proposal, state the change, the leaf work, the test, and the check (`./gradlew :weft-core:check`,
`verifyWeftDesignSystemLayout`, `verifyWeftDependencies`, `verifyWeftPlugins`). Do not open a PR from
this skill; hand the proposal to the main agent, who owns repository changes.

## 6. What to say instead of a workaround

| Tempting workaround | Why it is refused | Say instead |
| --- | --- | --- |
| `import androidx.compose.material3.Text` in a feature | Forbidden prefix; fails `verifyWeftDependencies` | `BasicText` shim + `WeftAnnotatedText` proposal |
| Copy Montage's `WantedSolidButton` into the screen | Leaks a provider type; breaks the one-system rule | `WeftButton` |
| `Modifier.background(Color(0xFF…))` for a brand chip | Hard-coded palette, breaks dark mode and other leaves | `theme.colors.*` or a `DESIGN.md`/leaf change |
| A second `install(...)` for a second design system | `DuplicateWeftPluginException` at runtime | one system, always |
| Hide the CTA with `opacity = 0f` while the keyboard opens | TDS explicitly warns against animating opacity/bottom on IME | resize/translate, or `imePadding()` |
