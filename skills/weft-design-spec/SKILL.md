---
name: weft-design-spec
description: "Author DESIGN.md at the app root before writing screen UI: define visual direction, light/dark mode, WeftTheme semantic tokens, component patterns, and screen guardrails in the open DESIGN.md format, then lint and verify against the installed design system. Use before building screens in a Weft app, or when documenting or revising an app visual identity."
---

# Weft Design Spec

An app's visual identity is a written artifact, not a set of choices improvised per screen. Every
Weft app records those decisions in `DESIGN.md` at the **app root** — beside `WEFT.md` and the
root `AGENTS.md` — using Google's open `DESIGN.md` format (`alpha`,
[google-labs-code/design.md](https://github.com/google-labs-code/design.md),
[@google/design.md](https://www.npmjs.com/package/@google/design.md)) mapped onto Weft's semantic
design tokens in `:weft-core`. Copy [the starter template](references/DESIGN.template.md) to the
app root to start.

## The rule that decides the shape of the work

One file per app, authored **before writing screen UI**, in this order:

1. **Profile and design system** — already recorded in `WEFT.md` (`:weft-designsystem:montage` by
   default, `:weft-designsystem:material3`, or `:weft-designsystem:miuix`).
2. **`DESIGN.md` at the app root** — the visual direction, light/dark preference, semantic token
   mapping, component patterns, and guardrails for the whole app.
3. **Feature screens** — Compose code governed by [`../weft-ui/SKILL.md`](../weft-ui/SKILL.md)
   that reads `LocalWeftTheme.current` and composes `Weft*` components.

An agent that skips step 2 invents a palette, type scale, and padding rhythm on every screen, and
no reviewer can diff a visual decision that was never written down. `DESIGN.md` lives once at the
app root, never per module, because every feature shares one design system and one theme contract.

`DESIGN.md` is not read at runtime and not compiled. It is the reviewable record and the input to
every UI generation session, so it must agree with the code; authoring it first is what keeps the
file and the screens in sync. `@google/design.md` is a dev-time CLI, never an app or Gradle
dependency: do not add it to `gradle/libs.versions.toml`, any `build.gradle.kts`, or
`harness/dependency-policy.json`.

Two `:weft-core` constraints shape what `DESIGN.md` may claim:

- **No app-side palette.** `WeftApp(weft)` applies the installed design system and
  `WeftThemeProvider(isDarkTheme = ...)` selects only a light/dark mode, resolving
  `isDarkTheme ?: designSystem.preferredDarkTheme ?: isSystemInDarkTheme()` where
  `preferredDarkTheme` comes from `install(MontageDesignSystem) { darkTheme = true | false | null }`
  (`null` follows the system). An app cannot inject custom colours, radii, or type ramps through
  `WeftThemeProvider`. A brand colour that no semantic role carries is a design-system or policy
  change, not a screen-level override, and a screen never imports `MaterialTheme`, `MiuixTheme`, or
  `montage` types.
- **No tabular-figure switch on `WeftText`.** `WeftText` accepts a `WeftTextRole`, not a
  `TextStyle`, so a screen cannot set `fontFeatureSettings = "tnum"` directly. Declare
  `fontFeature: "tnum"` on the numeric typography token in `DESIGN.md` as a requirement on the
  design-system leaf, and have screens render the role `DESIGN.md` names rather than hand-rolling a
  `TextStyle`.

Two other platform facts belong in the record rather than in custom tokens: navigation motion comes
from `WeftNavTransitions` (5% slide plus fade) in `:weft-navigation`, not from design tokens, and
`WeftTheme` exposes no elevation or shadow token, so depth is expressed with `surface`,
`surfaceVariant`, and `outline`.

## Google's DESIGN.md format

A `DESIGN.md` file is one plain-text document with two layers:

1. **YAML design tokens** in front matter at the top of the file and/or in fenced `yaml` blocks
   inside the matching `##` section. YAML carries the normative values; prose explains when and how
   to use them. Each top-level key (`colors`, `typography`, `rounded`, `spacing`, `motion`,
   `components`, plus metadata `version`, `name`, `description`, `omitted`) may appear at most once
   across the entire file.
2. **Markdown prose under `##` headings**, placed in the spec's canonical order. Any section may be
   omitted, but a present section out of order triggers a `section-order` warning.

| # | Canonical section | Accepted aliases |
| --- | --- | --- |
| 1 | `## Overview` | `Brand & Style` |
| 2 | `## Colors` | — |
| 3 | `## Typography` | — |
| 4 | `## Layout` | `Layout & Spacing` |
| 5 | `## Elevation & Depth` | `Elevation` |
| 6 | `## Shapes` | — |
| 7 | `## Motion & Micro-interaction` | `Motion & Micro-interactions`, `Motion` |
| 8 | `## Voice & Content Strategy` | — |
| 9 | `## Components` | — |
| 10 | `## Do's and Don'ts` | — |

Supported YAML token types:

| Type | Format | Example |
| --- | --- | --- |
| Color | Any CSS colour string (hex, `rgb()`, `oklch()`, named) | `"#0F172A"` |
| Dimension | Number with `px`, `em`, or `rem` (never `dp`) | `16px` |
| Typography | Object with `fontFamily`, `fontSize`, `fontWeight`, `lineHeight`, `letterSpacing`, `fontFeature`, `fontVariation` | `fontSize: 16px` |
| Motion | Object with `duration` (`100ms`), `delay`, `timingFunction` | `duration: 150ms` |
| Token reference | Quoted `{path.to.token}` string | `"{colors.primary}"`, `"{rounded.medium}"` |
| Component | Name mapped to `backgroundColor`, `textColor`, `typography`, `rounded`, `padding`, `size`, `height`, `width` | `button-primary` |

Nested YAML groups flatten to dot paths (`colors.brand.cyan`). The format has no `dp` unit: record
every Weft spacing and corner token at `1dp -> 1px` (`8.dp` is written `8px`, never `8dp`). Quote
every `{path.to.token}` reference and hex colour in YAML so the parser reads strings rather than
flow mappings or comments.

The `omitted` metadata key accepts **only token groups** (`colors`, `typography`, `rounded`,
`spacing`, `components`), never prose section names. Listing `motion`, `voice`, `elevation`, or
`layout` in `omitted` fails with an `unknown-omission` warning; leave unused prose sections out
without mentioning them in `omitted`.

## Required sections for a Weft app

Write these eight sections in canonical order. Do not skip sections that govern `:weft-core`
tokens, and do not reorder them. The two prose sections this list leaves out, `## Motion &
Micro-interaction` and `## Voice & Content Strategy`, are optional: write them when the app has own
copy or animation rules worth recording, and leave them out otherwise.

### `## Overview`

State the visual direction and mood: the product domain, the personality in two or three
adjectives, what the UI must not feel like, and the **light/dark preference**. The recorded mode
must match the app's `install(...) { darkTheme = ... }` (`true`, `false`, or `null` to follow the
system) and state which mode the documented palette values describe. A mismatch between `DESIGN.md`
and `darkTheme` produces a dark palette documented against a light runtime or the reverse.

### `## Colors`

Map every colour to one of the 17 `WeftColors` roles on `LocalWeftTheme.current.colors`, one line
each stating its meaning and where it is used:

`primary`, `onPrimary`, `secondary`, `onSecondary`, `background`, `onBackground`, `surface`,
`onSurface`, `surfaceVariant`, `onSurfaceVariant`, `outline`, `error`, `onError`, `success`,
`onSuccess`, `disabledContainer`, `onDisabled`.

Name the palette colour in prose beside the systematic token name (for example, "gauge cyan —
`primary`") so reviewers can discuss both the hue and the role. State the contrast rules
explicitly: body text at least 4.5:1 against its surface, large text and icons at least 3:1, and
never paint `onPrimary` directly on `background`.

State that the YAML colour values mirror what the installed design-system leaf resolves and are not
an app-side override. For Montage (`:weft-designsystem:montage`), the leaf maps `primary` to
`primaryNormal`, `secondary` to `primaryStrong`, `background` to `backgroundNormalNormal`,
`surface` to `backgroundElevatedNormal`, `surfaceVariant` to `backgroundNormalAlternative`,
`outline` to `lineNormalNeutral`, `error` to `statusNegative`, and `success` to `statusPositive`.

### `## Typography`

Document the six `WeftTypography` / `WeftTextRole` roles on `LocalWeftTheme.current.typography`
with each role's job and the hierarchy rule (at most one `display` per screen, descending emphasis
below it):

| `WeftTextRole` | `WeftTypography` token | Montage scale | Job |
| --- | --- | --- | --- |
| `Display` | `display` | `display1Bold` | Screen hero or splash statement (at most one per screen) |
| `Headline` | `headline` | `heading1Bold` | Section headline above a group of content |
| `Title` | `title` | `title1Bold` | Screen, card, or dialog title |
| `Body` | `body` | `body1ReadingRegular` | Default reading text |
| `Label` | `label` | `label1Medium` | Control labels and short emphasized text |
| `Caption` | `caption` | `caption1Regular` | Supporting text, metadata, and footnotes |

Numeric readouts — telemetry, prices, durations, and distances — carry `fontFeature: "tnum"` on a
numeric token (`body-numeric`) so digits hold fixed width without horizontal jitter. Because
`WeftText` accepts a `WeftTextRole` rather than a `TextStyle`, that token documents a requirement
on the design-system leaf; screens still pass the role `DESIGN.md` assigns.

### `## Layout`

Express the 4dp grid through the seven `WeftSpacing` tokens on `LocalWeftTheme.current.spacing`,
recorded at `1dp -> 1px` in YAML:

| Token | Compose `Dp` | YAML value | Typical use |
| --- | --- | --- | --- |
| `xxs` | `2.dp` | `2px` | Hairline separation between tightly coupled elements |
| `xs` | `4.dp` | `4px` | Icon-to-label gap and compact inline spacing |
| `sm` | `8.dp` | `8px` | Related row spacing and compact control padding |
| `md` | `12.dp` | `12px` | Gap between sibling cards and default control padding |
| `lg` | `16.dp` | `16px` | Screen horizontal gutter and standard card padding |
| `xl` | `24.dp` | `24px` | Section break and modal content padding |
| `xxl` | `32.dp` | `32px` | Major layout separation |

Record the app's screen gutter, card padding, gap between cards, and section spacing against these
tokens. Screen code reads `LocalWeftTheme.current.spacing.lg`, never a literal `16.dp`, so rhythm
stays uniform across features and design-system leaves.

### `## Elevation & Depth`

`WeftTheme` exposes no elevation or shadow token. Express depth with colour and border contrast
instead: `surface` for default containers (cards, bars, panels), `surfaceVariant` for nested or
grouped content inside a surface, and `outline` for dividers and borders. Record the maximum
container nesting depth the app permits; two container levels (`surface` containing
`surfaceVariant`) is the working maximum before visual hierarchy flattens.

### `## Shapes`

Map the four `WeftShapes` tokens on `LocalWeftTheme.current.shapes` (`1dp -> 1px` in YAML, `pill`
recorded as `999px`) to concrete components:

- `small` (`4.dp` / `4px`): chips, badges, and compact inline controls.
- `medium` (`8.dp` / `8px`): cards, text fields, and buttons.
- `large` (`16.dp` / `16px`): modal sheets, dialogs, and hero panels.
- `pill` (circle / `999px`): switch tracks and pill indicators.

### `## Components`

Define component tokens in YAML using `{colors.*}`, `{typography.*}`, `{rounded.*}`, and
`{spacing.*}` references for `button-primary`, `button-secondary`, `button-text`, `card`, `field`,
`top-bar`, `bottom-cta`, `snackbar`, `dialog`, `sheet`, `divider`, and the state containers a screen
really uses (`status-chip` on `success`/`onSuccess`, `control-disabled` on
`disabledContainer`/`onDisabled`). Wiring these component entries is not optional:
`@google/design.md lint` checks WCAG AA contrast **only** on component
`textColor`/`backgroundColor` pairs, so a palette that no component references gets zero automated
contrast checking, and each such colour is reported as an `orphaned-tokens` warning until a component
uses it. A status or disabled colour that nothing references is usually a state the app forgot to
define.

Map the components onto the `:weft-core` primitives (`WeftText`, `WeftButton` with
`WeftButtonVariant.Primary`/`Secondary`/`Text`/`Glass`, `WeftTextField`, `WeftSwitch`, `WeftCard`,
`WeftTopBar` and its `WeftTopBarItem`/`WeftMenuItem` data form, `WeftDivider`, `WeftSurface`,
`WeftScaffold`, `WeftListItem`, `WeftChip`, `WeftSegmentedControl`, `WeftSlider` (arrives with `0.9.0`),
`WeftBottomNavigation`, `WeftBottomSheet`, `WeftActionSheet`, `WeftDialog`,
`WeftAlertDialog`/`WeftConfirmDialog`, and `WeftSnackbarHost(rememberWeftSnackbarState())` with
`state.show(...)`) and record these pattern rules in prose:

- **Primary CTA:** place a screen's primary action in `WeftScaffold(bottomBar = { ... })` with a
  `WeftButtonVariant.Primary` `WeftButton`, not as a floating button inside scrolling content. A
  floating `WeftButtonVariant.Glass` control over a map or a camera preview is not a CTA: it is one
  or two secondary controls, and it draws the `Secondary` look on every platform without the
  material.
- **Transient confirmation:** emit short confirmations through `WeftSnackbarHost` wired into
  `WeftScaffold`'s `snackbarHost` slot.
- **Interruptions and choices:** use `WeftDialog` for a short decision that blocks the screen; use
  `WeftBottomSheet` for a longer form or list-shaped choice, and `WeftActionSheet` for a short list of
  commands on one object (change, remove, cancel), passing the opening control's window rectangle as
  `anchor` so iOS shows the popover the platform expects. A destructive choice is
  `WeftActionSheetItem(destructive = true)`, never a red-styled button of your own.
- **Empty, loading, and error states:** define one presentation for each state, naming the colour
  role that paints it and the recovery action it offers. An error state must never reuse `surface`
  alone without the `error` role, because silent neutral errors blend into normal cards.
- **Icons:** keep icon tint aligned with the text beside it (`onSurface` or `onSurfaceVariant` on
  surfaces, `onPrimary` inside a filled button). Launcher icon generation and platform placement
  belong to [`../weft-icon/SKILL.md`](../weft-icon/SKILL.md).

### `## Do's and Don'ts`

Write crisp one-sentence guardrails covering every invariant that screen reviews check:

- Keep one vertical scroll container per screen (one root `LazyColumn`, or
  `Modifier.verticalScroll(rememberScrollState())` for a fixed screen) — never nest vertical
  scrollables; follow [`../weft-ui/SKILL.md`](../weft-ui/SKILL.md).
- Never nest a card inside a card beyond one container level.
- Never write a literal colour, corner radius, or `dp` spacing value in screen code; read
  `LocalWeftTheme.current`.
- Preview every UI composable: every concrete `@Composable` carries `@Preview @Composable` coverage
  with deterministic sample state (or function-level `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")`
  with `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` on the directly preceding line when
  non-previewable).
- Never install or declare a second design system alongside the one recorded in `WEFT.md`.
- Never import `MaterialTheme`, `MiuixTheme`, `androidx.compose.material*`,
  `org.jetbrains.compose.material*`, `top.yukonga.miuix.*`, or `run.thespot.montage.*` in an app or
  feature module.
- Never copy a hex colour, font size, or pixel value out of `DESIGN.md` into Kotlin — read the
  matching `WeftTheme` token instead.
- Never invent ad-hoc navigation animations; keep `WeftNavTransitions` (5% slide plus fade) from
  `:weft-navigation`.

## Editing an existing app

When screens already exist and the app has no `DESIGN.md`, author `DESIGN.md` from the current
code first so it records the shipped visual state honestly. That initial file is a review artifact,
not a redesign. Compare the file and the screens against the rules above, list the violations, and
fix only the violations the review records. Writing `DESIGN.md` must never become a silent visual
redesign of a shipped screen; intentional visual changes belong in a separate revision reviewed
with `diff`.

## Verify

Run the `DESIGN.md` linter first:

```bash
npx --yes @google/design.md lint DESIGN.md
```

`lint` writes a JSON report `{ findings: [...], summary: { errors, warnings, infos } }` to stdout
and exits `1` when any error is present (`0` otherwise). Any error blocks progress. Read every
warning and either fix it or explain in one line why it stands.

| Rule | Severity | What it catches |
| --- | --- | --- |
| `broken-ref` | error | Unresolved `{colors.x}`, `{rounded.x}`, or `{typography.x}` reference, including inside `components` |
| `contrast-ratio` | warning | Component `textColor`/`backgroundColor` pair below WCAG AA 4.5:1 (component pairs only) |
| `missing-primary` | warning | No `primary` colour token defined |
| `missing-typography` | warning | Colours defined without typography tokens |
| `orphaned-tokens` | warning | A colour token defined but never referenced by any component |
| `section-order` | warning | A `##` section placed out of canonical order |
| `unknown-omission` | warning | An unsupported name (such as a prose section) listed in `omitted` |
| `missing-sections` | info | No `spacing` or `rounded` tokens declared |
| `token-summary` | info | Inventory summary of parsed tokens |

Use `npx --yes @google/design.md diff DESIGN.md DESIGN-v2.md` whenever a revision changes tokens or
sections so reviewers see the exact design delta, and
`npx --yes @google/design.md export --format dtcg DESIGN.md` when exporting W3C DTCG JSON.

The linter runs on the developer's machine or an agent session, not in the app's build or CI: no
Gradle task, CI job, or dependency-policy entry installs Node or `@google/design.md`.

Then run the Weft checks: `./scripts/verify.sh` inside a Weft checkout, and
`./gradlew verifyWeftPlugins verifyWeftDependencies` inside the app, followed by reading each
screen against `DESIGN.md`. The linter knows nothing about Kotlin, Compose, or `LocalWeftTheme`:
it cannot see a hardcoded `Color(...)`, a literal `16.dp`, or a screen that ignores the file. A
green `lint` proves `DESIGN.md` is internally consistent, not that the app follows it.

## Verification commands

~~~bash
npx --yes @google/design.md lint DESIGN.md
npx --yes @google/design.md diff DESIGN.md DESIGN-v2.md
./scripts/verify.sh                                 # in a Weft checkout
./gradlew verifyWeftPlugins verifyWeftDependencies  # in the app
~~~
