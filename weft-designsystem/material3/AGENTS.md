# `:weft-designsystem:material3` Library

## Role

`weft-designsystem-material3` is the Compose Multiplatform Material 3 implementation of the shared
`WeftDesignSystem` capability. It publishes as `run.thespot.weft:weft-designsystem-material3` and is
version-aligned by `:weft-bom`. It maps `MaterialTheme`'s color scheme, typography, and shapes onto
Weft's semantic tokens and draws every shared component with Material 3. Material 3 types stay
inside this module; the public contract is `:weft-core`'s `WeftDesignSystem`.

## Entry points

- `Material3DesignSystem.kt` exposes the `Material3DesignSystem` plugin object, its
  `WeftDesignSystemConfig` (`darkTheme`), and the implementation that renders the shared components
  with `MaterialTheme`, `Text` (plain and annotated), `Button`, `OutlinedButton`, `TextButton`,
  `OutlinedTextField`, `Switch`, `Card`, `TopAppBar`, `HorizontalDivider`, `Surface`, `ListItem`,
  `FilterChip`, `Icon`, `NavigationBar`, `Scaffold`, `ModalBottomSheet`, `AlertDialog`, and
  `Snackbar`. The row's
  click is `Modifier.clickable` (`ListItem` has no `onClick`), the chevron is a private
  `ImageVector` in this file, and the skeleton is a private composed placeholder: Material 3
  publishes none of the three, and `material-icons` stays out under the dependency policy. The
  bottom navigation is the native `NavigationBar`, which applies `NavigationBarDefaults.windowInsets`
  itself, so this leaf passes no gesture-bar padding of its own.
- `koin/Material3DesignSystemWeftContribution.kt` installs the plugin without configuration.
- `koin/Material3DesignSystemKoinModule.kt` is the Koin Annotations module for this artifact.

## Dependencies

- Depends on: `:weft-core` for the contracts, `org.jetbrains.compose.material3:material3` as an
  implementation dependency, and Koin Annotations for the contribution.
- Depended on by: applications that select Material 3. Do not depend on it from another
  design-system leaf.

## Rules

- Keep `androidx.compose.material3` out of every public signature; expose only the plugin object and
  its Koin types.
- Never add a second design system to a runtime; this plugin shares `type = WeftDesignSystem::class`
  with the other leaves, so a duplicate installation fails through the core check.
- Material 3 has no success color, so the adapter maps `success` onto the tertiary container and
  keeps that mapping documented rather than hard-coding a palette value.
- Read the mode from `isDarkTheme`; do not read the system setting inside the adapter.

## Verification

- `./gradlew :weft-designsystem:material3:check`
- `./gradlew :weft-core:check`
- `./gradlew verifyWeftDesignSystemLayout`
