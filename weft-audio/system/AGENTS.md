# `:weft-audio:system` Library

## Role

`weft-audio-system` implements the public `WeftAudioEngine` API from `:weft-core` using Android
framework players. It targets Android, iOS, Desktop JVM, and Web Wasm so a shared composition root
compiles everywhere; only Android plays packaged assets in this leaf.

## Entry points

- `SystemAudio` exposes the `SystemAudio` plugin and its `SystemAudioConfig`.
- `SystemAudioEngine` implements the public `WeftAudioEngine` API; Android plays packaged assets
  through SoundPool and MediaPlayer, while other targets report `Unavailable`.
- `SystemAudioWeftContribution` installs the engine for apps that collect `WeftContribution`.
- `initializeWeftAudio(context)` supplies Android's application context before runtime creation.

## Dependencies

- Depends on: `api(project(":weft-core"))`, Koin annotations, and Android framework APIs only.
- Depended on by: apps that select the system audio engine; never depend on another audio leaf.
- Hierarchy: this leaf sits under [the audio namespace guide](../AGENTS.md) and
  [the repository guide](../../AGENTS.md).

## Rules

- Keep engine SDKs and audio libraries out; Android uses framework APIs and other targets are
  honestly unavailable.
- Play packaged assets only. Remote cues fail with a reason that another streaming engine leaf is
  needed.
- Install exactly one audio engine per runtime.
- Initialize Android with `initializeWeftAudio(context)` in `Application.onCreate` before building
  the Weft runtime.
- Keep Android framework types in `androidMain`; the shared composition root must compile on every
  declared target.

## Limits

- Packaged assets only: a `WeftAudioSource.Remote` cue fails and says a streaming engine leaf is
  needed, because downloading and decoding belong to a leaf that says it does them.
- Gain changes are immediate: `SoundPool` has no gain ramp and `MediaPlayer.setVolume` is a step, so
  the cue's `fadeInMillis`/`fadeOutMillis` are applied as an instant change rather than a ramp. A leaf
  that ramps gain (an `AudioTrack` or `AVAudioEngine` implementation) honours them.
- One `SoundPool` and at most one focus holder per engine, which is what the one-engine rule protects:
  two engines would fight over focus and the loser's streams stop while its owner still thinks it is
  playing.
- Android only. iOS, Desktop JVM, and Web report `WeftAudioState.Unavailable` and fail every cue with
  the platform name, so a shared screen keeps one code path and says which target is silent.

## Verification

- `./gradlew :weft-audio:system:check`
- `./gradlew verifyWeftAudioLayout`
- `python3 scripts/weft.py verify`
