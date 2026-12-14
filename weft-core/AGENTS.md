# `:weft-core` Library

## Role

`weft-core` owns the plugin installation contract shared by every Weft capability library. It is published as `run.thespot.weft:weft-core` and version-aligned by `:weft-bom`. Apps and capability libraries depend on this artifact to declare plugins with a Ktor-style block:

~~~kotlin
val weft = Weft {
    install(NaverMap) {
        appKey = "naver-app-key"
    }
    install(WeftLogin) {
        redirectUri = "app://callback"
    }
}

val map = weft.get<MapPlugin>()
~~~

For modular applications, a library can expose a `WeftContribution` and the app
can pass all collected contributions to `Weft(contributions)`. Koin Annotations may collect those
library contributions, but Koin must remain outside this module and its public API.

The module contains no vendor SDK, platform adapter, or provider-specific implementation. It owns the shared installation contract, the provider-neutral map contract, and the provider-neutral design-system contract, and must stay free of Android and Apple framework types so that capability modules on `commonMain` can depend on it.

The `audio/` package owns the provider-neutral audio engine, cue, mix, and playback contracts.

Three pieces of the contract reach beyond installation:

- **`LocalWeft` and `WeftApp`** give composables the runtime without threading a parameter through
  every screen. When the runtime has a design system installed, `WeftApp` also applies that system's
  theme and provides its tokens. The provider-neutral map and design-system contracts also expose
  Compose UI and foundation types, so `weft-core` publishes the Compose runtime, UI, and foundation
  dependencies and applies the Compose compiler through the `weft.compose` convention. It keeps
  Material, vendor SDK, and platform framework types out of `commonMain`.
- **`WeftHealthCheck` and `WeftPlugin.healthCheck`** let each capability library describe the HTTP
  probe that proves its configured credential works. `Weft.healthChecks()` only collects the
  descriptions; running them belongs to `:weft-gradle-plugin` (`verifyWeftHealth`) or an admin tool.
- **`designsystem/`** holds the interchangeable UI layer: the `WeftDesignSystem` plugin type, the
  semantic token contracts (`WeftTheme`, `WeftColors`, `WeftTypography`, `WeftSpacing`,
  `WeftShapes`, `WeftTextRole`, `WeftButtonVariant`), the `WeftThemeProvider` that
  applies a leaf's theme, and the `WeftText`, `WeftAnnotatedText`, `WeftButton`, `WeftTextField`,
  `WeftSwitch`, `WeftCard`, `WeftTopBar`, `WeftDivider`, `WeftSurface`, `WeftListItem`,
  `WeftChip`, `WeftSegmentedControl`, `WeftSlider`, `WeftSkeleton`, `WeftStateView`,
  `WeftBottomNavigation`, `WeftScaffold`, `WeftBottomSheet`, `WeftActionSheet`, `WeftDialog`,
  `WeftAlertDialog`/`WeftConfirmDialog`, `WeftMenuItem`, and
  `WeftSnackbar`/`WeftSnackbarHost` components that delegate
  to the installed leaf. `WeftAlertDialog` is the data alert (`WeftAlertAction`,
  `WeftAlertTextField`), because a platform that presents its own alert can draw it only from
  values; `WeftActionSheet` and a bar control's `WeftMenuItem` rows are data for the same reason
  (`WeftActionSheetItem`, and a `UIMenu` row that carries an image where a `UIAlertAction` cannot),
  and they stay apart from the sheets and menus a screen composes itself. `WeftDialog` stays the
  dialog whose body is a composable slot. `WeftAnnotatedText` keeps an `AnnotatedString`'s spans and inline content
  and applies a paragraph line-break policy, and `WeftTextRole.Amount` is the body style with
  tabular figures for prices and balances. `WeftListItem` is one list row (headline, supporting
  text, side slots, chevron, separator, optional click), `WeftChip` selects one filter value,
  `WeftSkeleton` is a placeholder the caller sizes, `WeftStateView` is an empty, error, or
  offline state with one or two actions, and `WeftBottomNavigation` is the app's primary
  destination bar: two to five labelled destinations with an `ImageVector` each, a caller-owned
  `selectedIndex`, and the tapped index reported back; the wrapper rejects a bar outside that range
  before a leaf draws it. `WeftPersistentSheet` is the one core-only component: it composes
  `WeftSurface` and the theme tokens so a screen keeps a sheet on screen beside a map, because no
  leaf has a non-modal sheet; it does not delegate, it owns no mode of its own, and it leaves back
  navigation to the screen. `WeftScaffold` defaults `contentWindowInsets` to
  `WindowInsets.safeDrawing`, so a screen that applies its `innerPadding` stays clear of the status
  bar, display cutout, gesture bar, and iOS safe area, and its `snackbarHost` slot keeps the
  feedback bar above the bottom bar. `WeftTopBar` has two shapes: the slot version (a navigation
  slot and a trailing `RowScope`) that composes the bar itself, and a data version that takes a
  `WeftTopBarItem` list so a platform can draw the whole bar — the iOS 26 glass bar needs its
  content inside the material, above the Compose canvas. Both are contract members, so every leaf
  implements both in the release that adds one; the slot version stays for a bar that needs an
  arbitrary composable. A `WeftTopBarItem` either runs an action, opens a `WeftMenuItem` list, or
  does both (a tap and a long-press menu, the shape a system bar button has); a control whose whole
  purpose is its menu is the bar's overflow. The rows are data for the same reason the alert's are:
  the iOS glass bar hands them to a `UIMenu`, and a menu row draws an image where an action-sheet or
  alert row cannot. `WeftButtonVariant.Glass` is a request rather than a guarantee: a leaf with
  a glass material draws one, and every other leaf and system version draws the `Secondary` look,
  so a screen may ask for the material but never depend on how it looks.

## Game contract

- Package `run.thespot.weft.core.game` holds the provider-neutral game capability: `WeftGameEngine`
  (installed under `WeftGameEngine::class`, so one engine per runtime), the `WeftGamePlugin` base
  class, `WeftGameController` with its `StateFlow` lifecycle and replaying inbound message flow,
  `WeftGameState`, `WeftGameMessage`, `WeftGameBridge`, and `WeftGameView` /
  `rememberWeftGameController` with a HUD overlay.
- `WeftGameViewPreview` installs a placeholder engine, so the surface and the overlay stay
  previewable without a player. Every concrete composable here stays preview-covered.
- `WeftGameController` publishes `Flow` and `StateFlow`, which makes `kotlinx-coroutines-core` an API
  dependency of this module; the preview annotation adds `compose-ui-tooling-preview` as an
  implementation dependency only.
- See `docs/architecture/games.md` for the engine contract, `:weft-game:unity`, and `:weft-game:bevy`.

## Entry points

- `Weft.kt` and `WeftPlugin.kt` define the installation contract, and `WeftContribution.kt` is the modular entry point for a library that registers its own plugins.
- `WeftApp.kt` and `LocalWeft` hand the runtime to Compose; `WeftHealthCheck.kt` describes the credential probes a leaf reports.
- `map/` holds the provider-neutral map models and the Compose map content builder that every map leaf implements; `designsystem/` holds the design-system plugin type, tokens, theme provider, and shared components every design-system leaf implements.
- `designsystem/icons/WeftIcons.kt` is the built-in vector set: 37 stroked marks on the 24 dp grid that a screen passes wherever the contract takes an `ImageVector` (`WeftTopBarItem`, `WeftNavItem`, `WeftStateView`). `WeftIconGeometry.kt` builds them and stays internal; the geometry is Lucide 1.2.163 under the ISC licence, recorded in `THIRD_PARTY_NOTICES.md`.
- `designsystem/WeftScreenState.kt` is the one screen state (`Idle`, `Loading`, `Ready`, `Empty`, `Failed`), its `WeftScreenStateHost`, the 300/400 ms timing rules, and the `WeftGameState` mapping.
- `performance/` holds `WeftFrameBudget` (staged work inside a per-frame budget) and `WeftPerfReport` (worst frame, percentiles, long tasks, marks). Neither is a plugin and neither draws; `docs/architecture/performance.md` is their reference.

## Dependencies

- Depends on: the Kotlin standard library and Compose runtime, UI, and foundation; no vendor SDK and no Koin.
- Depended on by: every capability leaf (`:weft-map:*`, `:weft-designsystem:*`, `:weft-sensor:*`, `:weft-game:*`, `:weft-login`, `:weft-push`, `:weft-bluetooth`, `:weft-live`) and every consuming app.

## Milestones

- **M0 — Build and publication skeleton:** active. KMP Android and iOS targets use the shared convention; Phase 1 adds JVM 17 and `wasmJs` through the opt-in desktop convention. Apache-2.0 POM metadata and Central staging are configured.
- **M1 — Plugin installation core:** active. `WeftPlugin.type` (`KClass`), `WeftPlugin`, `WeftConfig`, `WeftContribution`, `Weft`, the `Weft { }` and `Weft(contributions)` factories, `Weft.get<T>()` / `Weft.getOrNull<T>()`, and duplicate/missing plugin errors are implemented in `commonMain`. Any capability plugin, including several implementations of one capability family, installs through this contract.
- **M1.5 — Compose entry point and health contract:** active. `LocalWeft` (`staticCompositionLocalOf`) and `WeftApp(weft) { ... }` provide the runtime to a composition and fail loudly when it is missing; `WeftHealthCheck` / `WeftPlugin.healthCheck` / `Weft.healthChecks()` describe the credential probes a capability reports. `commonTest` drives a headless composition, so the checks need no UI toolkit.
- **M2 — Consumer validation:** install a real capability plugin set (for example a map provider plus login) from a separate Gradle consumer, confirm the runtime resolves each capability, and review API stability and binary compatibility before a release candidate.

## Rules

- One plugin per plugin type. Implementations of one capability family declare the same type (`override val type: KClass<MapPlugin> = MapPlugin::class`), so a second installation must fail fast with `DuplicateWeftPluginException` instead of silently replacing the first. Do not add a replace or force-install option without a recorded decision. Every design-system leaf declares `type = WeftDesignSystem::class` for the same reason: an app installs exactly one.
- A design-system component is added here and in every `:weft-designsystem:*` leaf together. A screen never reaches for an underlying library, and a leaf never adds a component this module does not declare.
- A `WeftContribution` may only register plugins through the supplied `WeftConfig`; do not create another runtime registry or put Koin types in `weft-core`.
- The plugin type is the storage slot and is compared by `KClass`. Declare the shared capability interface, never a concrete provider class, unless that provider is meant to be a separate capability; consumers then resolve it with `weft.get<MapPlugin>()` and `weft.getOrNull<MapPlugin>()`.
- Keep `Context`, `Activity`, `UIViewController`, and vendor SDK types out of `commonMain`. A plugin that needs a platform type keeps it in its own platform source set or behind an injected boundary.
- Keep `prepare` side-effect free apart from building the configured instance. Bind into the runtime in `install`, which receives the completed registry, and resolve peer plugins there rather than in a constructor.
- Do not add dependencies to `commonMain` without a public API need. Compose runtime, UI, and
  foundation are accepted because the public `LocalWeft`/map contract exposes their types; keep
  Material, vendor SDK, and platform framework types out.
- Keep the module free of networking. A plugin describes its health check as data; running it is the build tool's or the app's decision.
- A capability library declares its own health check next to the plugin that owns the credential, and returns an empty list when it has no remote credential.
- Do not release the module before its consumer milestone is complete.

## Verification

- `./gradlew :weft-core:check`
- `./gradlew :weft-core:testAndroidHostTest`
- `./gradlew :weft-core:compileAndroidMain :weft-core:bundleAndroidMainAar`
- `./gradlew :weft-core:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-core:checkPomFileForIosArm64Publication :weft-core:checkPomFileForIosSimulatorArm64Publication`
