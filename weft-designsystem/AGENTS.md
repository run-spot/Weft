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
