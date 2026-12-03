# `:weft-game` Namespace

## Role

`:weft-game` is a Gradle namespace project, not a publication artifact. Game-engine integrations live in nested leaf modules. The current leaf is `:weft-game:unity` (`run.thespot.weft:weft-game-unity`), version-aligned by `:weft-bom`.

The shared contract - `WeftGameEngine`, `WeftGameController`, `WeftGameState`, `WeftGameMessage`, `WeftGameBridge`, `WeftGamePlugin`, `WeftGameView`, and `rememberWeftGameController` - lives in `:weft-core` under `run.thespot.weft.core.game`, next to the map and design-system contracts.

## Engine leaves

- One engine leaf installs one `WeftGameEngine`. Applications install exactly one game engine per `Weft` runtime; a second installation must fail through the core duplicate-plugin check.
- Keep engine SDK and platform framework types out of `commonMain`. Android player classes and the iOS `UnityFramework` are reached from the platform source sets only.
- Never add an engine binary to a leaf: a Unity export (`unityLibrary` AAR, `UnityFramework.xcframework`, WebGL build) belongs to the consuming application, and the leaf must build and publish without it.
- A leaf whose engine has no runtime on a target reports `WeftGameState.Unsupported` there instead of failing to build, so shared composition roots keep compiling.
- Publish the engine's Koin registration as a `WeftContribution` in `commonMain`; apply `weft.koin` here and keep Koin annotations in the leaf, not in `:weft-core`.
- Do not release an engine leaf without validating its platform publication metadata and a separate Android/iOS consumer that actually exports the engine.

## Hierarchy

This namespace sits under [the repository guide](../AGENTS.md); its engine leaf keeps
[its own landmark](unity/AGENTS.md).

## Verification

- `./gradlew :weft-game:unity:check`
- `./gradlew :weft-game:unity:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-game:unity:checkPomFileForAndroidPublication`
- `./gradlew verifyWeftGameLayout`

Do not run `:weft-game:check` or publish the namespace project; it has no code or artifact of its own.
