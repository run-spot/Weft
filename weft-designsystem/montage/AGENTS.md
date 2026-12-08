# `:weft-designsystem:montage` Library

## Role

`weft-designsystem-montage` is the Montage KMP implementation of the shared `WeftDesignSystem`
capability. It publishes as `run.thespot.weft:weft-designsystem-montage` and is version-aligned by
`:weft-bom`. It maps Montage's `WantedColorScheme`, `WantedTypography`, and shape tokens onto Weft's
semantic tokens (`WeftColors`, `WeftTypography`, `WeftSpacing`, `WeftShapes`) and draws the shared
components with Montage's buttons and text field plus Compose foundation for the primitives Montage
0.0.13 does not publish. Montage types stay inside this module; the public contract is
`:weft-core`'s `WeftDesignSystem`.

## Entry points

- `MontageDesignSystem.kt` exposes the `MontageDesignSystem` plugin object, its
  `WeftDesignSystemConfig` (`darkTheme`), and the private implementation that renders plain and
  annotated text, buttons, text fields, switches, cards, top bars, dividers, surfaces, list rows
  (`WantedListCell`), chips (`WantedChip`), skeletons (`WantedSkeletonRectangle`), the empty-state
  view (`WantedFallbackView`), the bottom navigation (composed: a 56 dp strip over
  `WantedBottomAppBarDefaults.windowInsets`, icons drawn with `rememberVectorPainter`), the scaffold,
  the bottom sheet, the dialog, and the snackbar.
- `koin/MontageDesignSystemWeftContribution.kt` installs the plugin without configuration so an app
  can collect it with `getAll<WeftContribution>()`.
- `koin/MontageDesignSystemKoinModule.kt` is the Koin Annotations module for this artifact.

## Dependencies

- Depends on: `:weft-core` for `WeftDesignSystem` and the token contracts, `run.thespot.montage:montage-kmp`
  as an implementation dependency, and Koin Annotations for the contribution.
- Depended on by: applications that select Montage, the default design system. Do not depend on it
  from another design-system leaf.

## Rules

- Keep Montage types out of every public signature; expose only the plugin object and its Koin types.
- Never add a second design system to a runtime. This plugin declares
  `type = WeftDesignSystem::class`, so a duplicate installation must fail through the core check.
- A primitive or token that Weft screens need belongs to `:weft-core` and every leaf, not to this
  adapter alone.
- Read the mode from `isDarkTheme` and let `WeftThemeProvider` choose it; do not read the system
  setting inside the adapter.
- Add a component only when `:weft-core` declares it, and keep the adapter free of app-specific
  styling.

## Verification

- `./gradlew :weft-designsystem:montage:check`
- `./gradlew :weft-core:check`
- `./gradlew verifyWeftDesignSystemLayout`
