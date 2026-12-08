# `:weft-designsystem` Namespace

## Role

`:weft-designsystem` is a Gradle namespace project, not a publication artifact. The interchangeable
design-system leaves live in nested modules, and each one implements the same
`:weft-core` contract. The current leaves are `:weft-designsystem:montage`
(`run.thespot.weft:weft-designsystem-montage`), `:weft-designsystem:material3`
(`run.thespot.weft:weft-designsystem-material3`), and `:weft-designsystem:miuix`
(`run.thespot.weft:weft-designsystem-miuix`), all version-aligned by `:weft-bom`.

The namespace exists so an app can pick exactly one design system the same way it picks one map
provider. A leaf owns its underlying UI library behind the `WeftDesignSystem` contract, and no app
or feature module may depend on that library directly.

## Layout

- `montage/` adapts Montage KMP 0.0.13. Montage supplies tokens, buttons, and the text field; the
  few primitives it does not publish are drawn with Compose foundation inside the adapter.
- `material3/` adapts Compose Multiplatform Material 3.
- `miuix/` adapts the MIUIX Compose Multiplatform library (`top.yukonga.miuix.kmp:miuix-ui`).
- Every leaf keeps its Koin registration in `.../koin/` and publishes a `WeftContribution`.

## Relationships

- Each leaf depends on `:weft-core` and on exactly one underlying UI library, which stays
  `implementation` scope.
- Applications depend on exactly one leaf. The harness (`verifyWeftDependencies`, `verifyWeftPlugins`,
  and `scripts/weft.py verify`) rejects a second leaf, a direct underlying-library dependency, and a
  direct underlying-library import outside this namespace.
- Do not depend on one leaf from another leaf.

## Rules

- Keep every leaf on the same `WeftDesignSystem` contract; a new primitive is added to `:weft-core`
  and all leaves together, never to one leaf alone.
- `annotatedText` passes the string, its inline content, and its line-break policy through the
  leaf's own text primitive. None of the three primitives takes `lineBreak` as a parameter, so the
  policy rides in the role style's paragraph style. `WeftTextRole.Amount` resolves to the body style
  with `fontFeatureSettings = "tnum"` in every leaf.
- `listItem`, `chip`, `skeleton`, and `stateView` are the row and loading family. Montage renders all
  four natively (`WantedListCell`, `WantedChip`, `WantedSkeletonRectangle`, `WantedFallbackView`).
  Material 3 has no row click (`Modifier.clickable` supplies it), no icon set for the chevron, and no
  skeleton; MIUIX has no chip, no skeleton, and no empty-state view. Those gaps are composed inside
  the leaf from foundation and the leaf's own tokens, and each leaf's `AGENTS.md` names its gap. A
  composed chip keeps `Modifier.selectable` so its selected state still reaches accessibility
  services, and a static row (`onClick == null`) must carry no click modifier at all.
- `bottomNavigation` is the primary destination bar: two to five items that the caller selects and
  the leaf only draws. Material 3 (`NavigationBar`/`NavigationBarItem`) and MIUIX
  (`NavigationBar`/`NavigationBarItem`) have the component natively and own its window insets, tint,
  and press feedback. Montage 0.0.13 publishes only a bottom app bar's insets
  (`WantedBottomAppBarDefaults.windowInsets`), so that leaf composes a 56 dp bar with
  `Modifier.selectable(role = Role.Tab)` per item and draws each item's `ImageVector` through
  `rememberVectorPainter`. An item's icon is the app's own `ImageVector` until Weft ships an icon
  set, and a bar of one or six items is rejected in `:weft-core` rather than drawn. On iOS 26 and
  newer the Montage leaf draws that same bar as the system glass material through its `WeftGlassKit`
  Swift façade; the contract, the items, and the selection stay unchanged, and iOS 16 to 25 keeps
  the Compose bar.
- Install exactly one design system per runtime. All leaves declare `type = WeftDesignSystem::class`,
  so a second installation must fail through the core duplicate-plugin check.
- Do not expose an underlying library type in a public signature. The only public API of a leaf is
  its plugin object, its Koin module, and its `WeftContribution`.
- Do not release a leaf without a consumer build that renders with it on Android and iOS.

## Verification

- `./gradlew :weft-designsystem:montage:check`
- `./gradlew :weft-designsystem:material3:check`
- `./gradlew :weft-designsystem:miuix:check`
- `./gradlew verifyWeftDesignSystemLayout`
- `python3 scripts/weft.py verify`

Do not run `:weft-designsystem:check` or publish the namespace project; it has no code or artifact
of its own.
