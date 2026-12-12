---
name: weft-audio
description: "Give a Weft app or game sound through the provider-neutral WeftAudioEngine contract: one installed engine, buses, one-shots, parameterised loops, ducking, lifecycle (background, audio focus, silent mode), the core/audio module convention, and the platform routes and dependency-policy-clean choices per target. Use when an app plays any sound."
---

# Weft Audio

Use this skill when an app or game makes a sound: a tap, an impact, an engine note, a soundtrack, a
voice line. Read `docs/architecture/audio.md` first - it owns the contract, the mixing model, the
lifecycle, and the per-target routes this skill routes work through. Read the selected project's
`WEFT.md` and the nearest `AGENTS.md` before changing modules, and follow
`docs/architecture/dependency-policy.md` for every dependency you are tempted to add (there is no
audio library on the allowlist; every route here uses platform APIs).

## The rule that decides the shape of the work

Weft installs exactly one audio engine per runtime, the same way it installs one map provider and one
game engine. Audio is a capability: `WeftAudioEngine` from `:weft-core`, installed with
`Weft { install(SystemAudio) }` or a `WeftContribution`. Do not add a second engine, a fallback
engine, or a per-platform branch to a screen. A screen reads the capability:

```kotlin
val audio = rememberWeftAudioEngine()
audio.play(Sfx.Tap)
```

If a product needs sound a leaf cannot make - a streamed soundtrack, a decoder the leaf does not
ship, a target the leaf reports `Unavailable` on - it becomes another leaf implementing
`WeftAudioEngine`. Screens do not change, and two engines still fail the duplicate-install check.

## What you may and may not add

- Add one audio leaf to the app's composition root (`run.thespot.weft:weft-audio-system`) or install
  it through its `SystemAudioWeftContribution`.
- Add the app's own `core/audio` module: the cue table, the sound director, and the bus gains the
  settings screen writes. This is app code, not a library.
- Do not add an audio library. `SoundPool`, `MediaPlayer`, `AVAudioPlayer`, `AudioContext`,
  `javax.sound.sampled` are platform APIs; `ExoPlayer` media, FMOD, SoLoud, and similar are a policy
  change and a leaf, not an app dependency.
- Do not import a leaf package from a feature. Features resolve `WeftAudioEngine`; they never name
  `SystemAudio`.
- Do not put a cue path, a gain, or a bus choice in a screen. Cues are constants in `core/audio`.
- Fetch real CC0 sounds with `assetkit` instead of inventing placeholder audio; it is a dev-time CLI,
  never an app dependency.

## Setting it up

1. Install the engine in the composition root (or let the contribution do it):

   ```kotlin
   val weft = Weft {
       install(SystemAudio) {
           maxVoices = 24
           musicGain = 0.7f
           autoSuspendOnBackground = true
           requestAudioFocus = true
       }
   }
   ```

2. On Android, call `initializeWeftAudio(applicationContext)` from `Application.onCreate` before the
   runtime is built. Without it the engine reports `Unavailable` naming that call, and every `play`
   fails honestly.

3. Create `core/audio` with the cue table, one sound director that owns the loops, and the settings
   that write `setBusGain`. Features call the director, not the engine, when an event has to play a
   sound.

4. Ship the assets: OGG Vorbis on Android and the Web, one recording per loop, short and mono for
   `Ui`/`Sfx`.

## Sounds you will write

```kotlin
// core/audio/Sfx.kt - one constant per sound, named for the event
object Sfx {
    val Tap = WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg"))
    val EngineIdle = WeftAudioCue.loop(WeftAudioSource.Asset("audio/engine_idle.ogg"))
    val TyreRoad = WeftAudioCue.loop(WeftAudioSource.Asset("audio/tyre_road.ogg"))
    val Music = WeftAudioCue.music(WeftAudioSource.Asset("audio/music_bed.ogg"))
}
```

- **One-shot**: `audio.play(Sfx.Tap)` and forget it. A one-shot that needs its end observed collects
  `handle.state`.
- **Loop**: keep the handle and move it while it runs. `handle.update(WeftAudioParameters(gain, rate))`
  is the whole parameterised surface - engine RPM is `rate = rpm / idleRpm`, throttle is `gain`.
- **Cross-fade**: two loops whose gains move in opposite directions. There is no "surface" parameter
  and there should not be.
- **Duck**: `val duck = audio.duck(WeftAudioBus.Music)` while a voice line plays,
  `duck.release(fadeMillis = 300)` when it ends. Do not stop and restart the music.
- **Stop what you started**: a screen's `DisposableEffect` or the director's scope stops its loops; a
  loop left running outlives the screen and drains the battery.

## Lifecycle: the engine's job, not the screen's

- `suspend()` / `resume()` cover the host: background, audio focus loss, and a deliberate game pause.
  A loop restarts on resume; a one-shot cut short is not replayed.
- Android requests audio focus with `USAGE_GAME` on `STREAM_MUSIC` and follows the host lifecycle
  through `ActivityLifecycleCallbacks`. Do not keep a player running in the background for a game.
- Apple honours the ring/silent switch with an `AVAudioSession` category `.ambient` for a game; do not
  choose `.playback` unless the product is audio-first.
- The Web needs a user gesture before `AudioContext` may start, and suspends on
  `document.visibilitychange`; a target that cannot play reports `Unavailable` instead of pretending.
- A screen never calls a platform audio API, and never pauses the engine for a reason the engine
  already handles.

## Target routes

`:weft-audio:system` plays packaged assets on Android and reports `Unavailable` on iOS, Desktop, and
Web, the same way `:weft-game:bevy` reports an engine it does not ship there. The route a new leaf
takes:

| Target | Route |
| --- | --- |
| Android | `SoundPool` for one-shots and loops (`play` with `-1`, `setRate`, `setVolume`), `MediaPlayer` for a soundtrack (`isLooping`, `PlaybackParams.speed`), `AudioManager` for focus |
| iOS | `AVAudioPlayer` for packaged files (`rate`, `numberOfLoops`, `volume`) or `AVAudioEngine` with `AVAudioUnitTimePitch` when pitch must move independently of speed |
| Desktop JVM | `javax.sound.sampled` `Clip`/`SourceDataLine` for WAV/AIFF; the JDK ships no MP3/OGG decoder |
| Web (`wasmJs`) | WebAudio `AudioContext` + `AudioBufferSourceNode` (`playbackRate`, `loop`, `GainNode`) |

Report `WeftAudioState.Unavailable(reason)` where a target has no runtime rather than shipping a
silent stub that pretends to play, and keep the shared composition root compiling on every target.

## Mixing

- Buses are `Ui`, `Sfx`, `Music`, `Voice`. A screen picks the bus in the cue constant.
- `setBusGain` is app state: one settings screen writes it, everything else reads `busGain`.
- A duck is scoped and returned by `duck(...)`; two ducks on one bus do not stack, the deepest wins.
- Effective gain is `cue.gain * busGain * duck`; a leaf pushes a change to every live voice of the bus.

## Previewing and testing sound

Install `WeftAudioRecordingEngine` in a preview and in a UI test: the screen composes and behaves
exactly as in the app, and the engine records the cues, the duck releases, and the suspend reasons.

```kotlin
val audio = WeftAudioRecordingEngine()
val weft = Weft { install(WeftAudioRecordingPlugin(audio)) }
// ... compose the screen, tap the button ...
assertEquals(listOf(Sfx.Tap), audio.playedCues)
```

Preview every UI composable: each concrete `@Composable` in app sources needs `@Preview` coverage
with deterministic state (`verifyWeftPlugins` fails the build without it, `WEFT_MISSING_COMPOSE_PREVIEW`);
a preview never opens a device audio session.

## Verification

~~~bash
./gradlew :weft-core:jvmTest :weft-audio:system:check
python3 scripts/weft.py verify
~~~

Compilation and unit tests never prove a device is audible. A sound integration is not done until it
was heard on a device with the app backgrounded and resumed, a call answered, another app taking
audio focus, the media volume at zero, and the ring/silent switch where the target honours it. Say so
explicitly when reporting status.
