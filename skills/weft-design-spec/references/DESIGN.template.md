---
version: alpha
name: "Sample Weft App"
description: "Visual specification mapped to WeftTheme semantic tokens and Weft* components."
colors:
  primary: "#0B57D0"
  on-primary: "#FFFFFF"
  secondary: "#1E3A5F"
  on-secondary: "#FFFFFF"
  background: "#F8FAFC"
  on-background: "#0F172A"
  surface: "#FFFFFF"
  on-surface: "#0F172A"
  surface-variant: "#F1F5F9"
  on-surface-variant: "#475569"
  outline: "#CBD5E1"
  error: "#B91C1C"
  on-error: "#FFFFFF"
  success: "#15803D"
  on-success: "#FFFFFF"
  disabled-container: "#E2E8F0"
  on-disabled: "#475569"
typography:
  display:
    fontFamily: "system-ui, sans-serif"
    fontSize: 32px
    fontWeight: 700
    lineHeight: 40px
    letterSpacing: -0.5px
  headline:
    fontFamily: "system-ui, sans-serif"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 32px
    letterSpacing: -0.25px
  title:
    fontFamily: "system-ui, sans-serif"
    fontSize: 18px
    fontWeight: 700
    lineHeight: 26px
    letterSpacing: 0px
  body:
    fontFamily: "system-ui, sans-serif"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-numeric:
    fontFamily: "system-ui, sans-serif"
    fontSize: 16px
    fontWeight: 500
    lineHeight: 24px
    letterSpacing: 0px
    fontFeature: "tnum"
  label:
    fontFamily: "system-ui, sans-serif"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  caption:
    fontFamily: "system-ui, sans-serif"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
rounded:
  small: 4px
  medium: 8px
  large: 16px
  pill: 999px
spacing:
  xxs: 2px
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 24px
  xxl: 32px
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.label}"
    rounded: "{rounded.medium}"
    padding: "{spacing.md}"
  button-secondary:
    backgroundColor: "{colors.secondary}"
    textColor: "{colors.on-secondary}"
    typography: "{typography.label}"
    rounded: "{rounded.medium}"
    padding: "{spacing.md}"
  button-text:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.primary}"
    typography: "{typography.label}"
    rounded: "{rounded.small}"
    padding: "{spacing.sm}"
  card:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body}"
    rounded: "{rounded.medium}"
    padding: "{spacing.lg}"
  field:
    backgroundColor: "{colors.surface-variant}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body}"
    rounded: "{rounded.medium}"
    padding: "{spacing.md}"
  top-bar:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.title}"
    padding: "{spacing.lg}"
    height: 56px
  bottom-cta:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.label}"
    rounded: "{rounded.medium}"
    padding: "{spacing.lg}"
    height: 48px
  snackbar:
    backgroundColor: "{colors.on-surface}"
    textColor: "{colors.surface}"
    typography: "{typography.body}"
    rounded: "{rounded.medium}"
    padding: "{spacing.md}"
  dialog:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body}"
    rounded: "{rounded.large}"
    padding: "{spacing.xl}"
  sheet:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body}"
    rounded: "{rounded.large}"
    padding: "{spacing.xl}"
  divider:
    backgroundColor: "{colors.outline}"
    height: 1px
  status-chip:
    backgroundColor: "{colors.success}"
    textColor: "{colors.on-success}"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "{spacing.xs}"
  control-disabled:
    backgroundColor: "{colors.disabled-container}"
    textColor: "{colors.on-disabled}"
    typography: "{typography.label}"
    rounded: "{rounded.medium}"
    padding: "{spacing.md}"
---

# Sample Weft App Design Spec

Replace the sample copy and neutral values in this skeleton with the product's decisions and the
resolved tokens of the design system recorded in `WEFT.md`, then lint with
`npx --yes @google/design.md lint DESIGN.md`.

## Overview

State the product domain, two or three personality adjectives (for example, calm, direct, dense),
and what the UI must avoid (for example, ornamental chrome or marketing banners). Record the
light/dark policy to match `install(...) { darkTheme = ... }` (`null` follows the system) and name
which mode the palette values below describe (this starter documents the light mode).

## Colors

The neutral hex values in the YAML front matter are starter values and must be replaced with what
the installed design-system leaf (`:weft-designsystem:montage`, `:weft-designsystem:material3`, or
`:weft-designsystem:miuix`) resolves; they mirror the leaf and never act as an app-side override.
Name each palette hue beside its `WeftColors` role and maintain at least 4.5:1 contrast for body
text, at least 3:1 for large text and icons, and never draw `onPrimary` directly on `background`:

- `primary` (signal blue): fill for the primary action and strongest brand emphasis.
- `on-primary` (`onPrimary`, pure white): text and icons drawn on `primary`.
- `secondary` (deep slate): fill for secondary actions one step below `primary`.
- `on-secondary` (`onSecondary`, pure white): text and icons drawn on `secondary`.
- `background` (cool canvas): page background behind every surface.
- `on-background` (`onBackground`, deep ink): text and icons drawn directly on `background`.
- `surface` (crisp white): default container for `WeftCard`, `WeftTopBar`, dialogs, and sheets.
- `on-surface` (`onSurface`, deep ink): primary text and icons drawn on `surface`.
- `surface-variant` (`surfaceVariant`, soft mist): alternate container for grouped content and inputs.
- `on-surface-variant` (`onSurfaceVariant`, muted slate): secondary text, captions, and supporting icons.
- `outline` (hairline grey): `WeftDivider` lines and container borders.
- `error` (alert crimson): fill and accent for error banners, failed states, and destructive emphasis.
- `on-error` (`onError`, pure white): text and icons drawn on `error`.
- `success` (status green): fill and accent for positive confirmation and healthy status.
- `on-success` (`onSuccess`, pure white): text and icons drawn on `success`.
- `disabled-container` (`disabledContainer`, pale grey): fill of a disabled control.
- `on-disabled` (`onDisabled`, muted slate): text and icons drawn on `disabledContainer`.

## Typography

Select text styles only through `WeftText(role = WeftTextRole.*)` and keep at most one `Display`
element per screen with descending emphasis below it:

- `display` (`WeftTextRole.Display`): screen hero or single key statement.
- `headline` (`WeftTextRole.Headline`): major section header above a content group.
- `title` (`WeftTextRole.Title`): `WeftTopBar`, `WeftCard`, and `WeftDialog` titles.
- `body` (`WeftTextRole.Body`): default reading text across cards and forms.
- `body-numeric`: telemetry, prices, durations, and distances requiring `fontFeature: "tnum"` on
  the design-system leaf so digits keep fixed width; screens use the assigned `WeftTextRole`.
- `label` (`WeftTextRole.Label`): `WeftButton` labels, field captions, and compact emphasized text.
- `caption` (`WeftTextRole.Caption`): timestamps, metadata, and footnotes.

## Layout

Lay out every screen on the 4dp grid using `LocalWeftTheme.current.spacing` (recorded at `1dp -> 1px`
in YAML; never write literal `dp` values in screens):

- Screen horizontal gutter: `spacing.lg` (`16.dp`).
- Card inner padding: `spacing.lg` (`16.dp`).
- Gap between sibling cards or form controls: `spacing.md` (`12.dp`).
- Gap between distinct sections: `spacing.xl` (`24.dp`).
- Compact inline icon/text gaps: `spacing.xs` (`4.dp`) or `spacing.sm` (`8.dp`).

## Elevation & Depth

`WeftTheme` provides no shadow or elevation token. Separate layers with `surface` for primary
containers, `surfaceVariant` for grouped content inside a container, and `outline` for dividers
and borders. Allow at most two container levels (`surface` containing `surfaceVariant`).

## Shapes

Read corner radii from `LocalWeftTheme.current.shapes` (`1dp -> 1px` in YAML, `pill` as `999px`):

- `small` (`4.dp`): chips, tags, and compact text-button touch targets.
- `medium` (`8.dp`): `WeftCard`, `WeftTextField`, `WeftButton`, and `WeftSnackbarHost` banners.
- `large` (`16.dp`): `WeftBottomSheet`, `WeftDialog`, and hero surfaces.
- `pill` (circle): `WeftSwitch` tracks and pill badges.

## Components

Compose screens exclusively from `:weft-core` components (`WeftScaffold`, `WeftTopBar`,
`WeftSurface`, `WeftCard`, `WeftText`, `WeftButton`, `WeftTextField`, `WeftSwitch`, `WeftDivider`,
`WeftBottomSheet`, `WeftDialog`, `WeftSnackbarHost`):

- Primary CTA: place the screen's main action in `WeftScaffold(bottomBar = { ... })` using
  `WeftButton(variant = WeftButtonVariant.Primary)`, not as a floating button inside content.
- Transient confirmation: show feedback through `WeftSnackbarHost(rememberWeftSnackbarState())`
  wired into `WeftScaffold`'s `snackbarHost` slot.
- Modals: use `WeftDialog` for a short blocking confirmation and `WeftBottomSheet` for longer or
  list-shaped choices.
- Empty, loading, and error states: render empty states on `surface` with `onSurfaceVariant` copy
  and a single `WeftButtonVariant.Secondary` action; render loading states with stable layout
  bounds; render error states with the `error` / `onError` role and an explicit retry action, never
  plain `surface` alone.
- Icons: match icon tint to adjacent text (`onSurface`, `onSurfaceVariant`, or `onPrimary` inside
  a filled button).

## Do's and Don'ts

- Do render every screen inside `WeftScaffold` and keep one vertical scroll container per screen
  (one root `LazyColumn`, or `Modifier.verticalScroll(rememberScrollState())` for fixed screens).
- Do read every colour, typography role, spacing step, and shape from `LocalWeftTheme.current`.
- Do provide a `@Preview @Composable` with deterministic fake state for every concrete UI composable.
- Do keep `WeftNavTransitions` as the navigation transition set rather than writing custom screen transitions.
- Don't nest vertical scroll containers or nest cards deeper than one container level.
- Don't paste hex colours, font sizes, or `dp` literals from `DESIGN.md` into Kotlin screen code.
- Don't install a second design system or import `MaterialTheme`, `MiuixTheme`, or `montage` types in app or feature modules.
