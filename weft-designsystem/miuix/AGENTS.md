# `:weft-designsystem:miuix` Library

## Role

`weft-designsystem-miuix` is the MIUIX implementation of the shared `WeftDesignSystem` capability.
It publishes as `run.thespot.weft:weft-designsystem-miuix` and is version-aligned by `:weft-bom`.
MIUIX (`top.yukonga.miuix.kmp:miuix-ui` 0.9.4) is a Compose Multiplatform UI library with Android,
iOS, desktop, and web targets; this adapter maps its `Colors`, `TextStyles`, and component set onto
Weft's semantic tokens and shared components. MIUIX types stay inside this module; the public
contract is `:weft-core`'s `WeftDesignSystem`.

## Entry points

- `MiuixDesignSystem.kt` exposes the `MiuixDesignSystem` plugin object, its
  `WeftDesignSystemConfig` (`darkTheme`), and the implementation that renders plain and annotated
  text, buttons, text fields, switches, cards, top bars, dividers, surfaces, list rows
  (`BasicComponent`), the bottom navigation (`NavigationBar`), the scaffold, the overlay bottom
  sheet, the overlay dialog, and the snackbar with MIUIX components under `MiuixTheme`. MIUIX
  publishes no chip, no skeleton, and no empty-state view, so those three are composed here from
  its surface, text, button, and divider; the chip keeps `Modifier.selectable` for its
  accessibility state, and the chevron and skeleton pulse are private to this file. The bottom
  navigation is MIUIX's own `NavigationBar`, which keeps the caption-bar and gesture-bar insets
  under `defaultWindowInsetsPadding`; its item takes an `ImageVector` icon and a `String` label.
- `koin/MiuixDesignSystemWeftContribution.kt` installs the plugin without configuration.
- `koin/MiuixDesignSystemKoinModule.kt` is the Koin Annotations module for this artifact.

## Dependencies

- Depends on: `:weft-core` for the contracts, `top.yukonga.miuix.kmp:miuix-ui` as an implementation
  dependency, and Koin Annotations for the contribution.
- Depended on by: applications that select MIUIX. Do not depend on it from another design-system
  leaf.

## Rules

- Keep `top.yukonga.miuix.kmp` out of every public signature; expose only the plugin object and its
  Koin types.
- Never add a second design system to a runtime; this plugin shares `type = WeftDesignSystem::class`
  with the other leaves, so a duplicate installation fails through the core check.
- MIUIX follows Compose Multiplatform 1.12 and Kotlin 2.4, which matches the Weft toolchain tuple.
  Re-check that tuple before raising the MIUIX version.
- MIUIX has no dedicated success color, so the adapter maps `success` onto the tertiary container
  rather than hard-coding a palette value.
- Read the mode from `isDarkTheme` and let `MiuixTheme` apply it; do not read the system setting
  inside the adapter.

## Verification

- `./gradlew :weft-designsystem:miuix:check`
- `./gradlew :weft-core:check`
- `./gradlew verifyWeftDesignSystemLayout`
