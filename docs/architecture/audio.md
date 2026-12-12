# Audio

Weft treats audio as a capability, not as a library a screen reaches for. `:weft-core` owns a
provider-neutral audio contract, an audio leaf implements it for a platform, and an app installs
exactly one engine for its runtime. `:weft-audio:system` is the first implementation; a game that
streams a soundtrack, an app that plays a spatialised bed, or a target that needs a decoder Weft does
not ship becomes another leaf without changing a screen.

The reason is the same as for the game engine: a game built on Weft shipped silently. Grip-zero - a
driving game whose whole feedback loop is grip and slip - has no engine note, no tyre or surface
noise, and no interface sound, because nothing in Weft said where sound belongs. Every game that
followed would have re-invented the layer, or skipped it again.

## The contract in `:weft-core`

Package `run.thespot.weft.core.audio`:

| Type | Responsibility |
| --- | --- |
| `WeftAudioEngine` | Capability installed under `WeftAudioEngine::class`: `id`, `displayName`, `state`, `play`, `busGain`, `setBusGain`, `duck`, `suspend`, `resume`, and `dispose`. Implementations declare this plugin type, so one runtime holds one engine. |
| `WeftAudioPlugin<TConfig>` | Base class for an engine plugin: fixes the plugin type and keeps an empty install hook. A leaf supplies its configuration type, name, and `prepare`. |
| `WeftAudioBus` | `Ui`, `Sfx`, `Music`, `Voice` - the four buses a screen mixes and the unit a duck targets. |
| `WeftAudioCue` | One sound: `source`, `bus`, `gain`, `rate`, `loop`, `fadeInMillis`, `fadeOutMillis`. A value a screen keeps as a constant. |
| `WeftAudioSource` | `Asset(path)` or `Remote(url)` - where the bytes come from, never how they are loaded. |
| `WeftAudioHandle` | The engine's grip on one sound: `state`, `update(WeftAudioParameters)`, `stop(fadeOutMillis)`. |
| `WeftAudioParameters` | What a running loop reports: `gain` and `rate`. This is the parameterised-loop surface. |
| `WeftAudioPlaybackState` | `Preparing`, `Playing`, `Stopped`, `Failed(reason)` - what the platform actually reached. |
| `WeftAudioState` | `Ready`, `Suspended(reason)`, `Unavailable(reason)`, `Error(message)` - the one state the app shares. |
| `WeftAudioDuck` | A scoped reduction of one bus: `bus`, `level`, `release(fadeMillis)`. |
| `WeftAudioRecordingEngine` | An engine that records what it was asked to play, for previews and tests. |

```kotlin
val weft = Weft {
    install(SystemAudio) {
        maxVoices = 24
        musicGain = 0.7f
    }
}
val audio = weft.get<WeftAudioEngine>()
audio.play(WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg")))
```

A screen never names a provider:

```kotlin
@Composable
fun StageSelectScreen(stages: List<WeftGameStage>, onStart: (WeftGameStage) -> Unit) {
    val audio = rememberWeftAudioEngine()
    // ...
    WeftButton(text = "Start", onClick = {
        audio.play(WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg")))
        onStart(stage)
    })
}
```

### The one-engine rule

Audio is installed exactly like the map provider, the design system, and the game engine: one
implementation per runtime. `WeftAudioPlugin` fixes `type` to `WeftAudioEngine::class`, so a second
installation fails with `DuplicateWeftPluginException` while the runtime is built, and
`verifyWeftPlugins` fails source that tries anyway. The rule is not bookkeeping. Two engines on
Android are two `AudioManager` focus holders and two `SoundPool`s; the one that loses focus has its
streams stopped while its owner still believes it is playing, and the bug shows up as "sound
sometimes stops" a long way from the install.

A product that needs more than one engine needs one engine with more buses, not two engines. If a
target genuinely needs an implementation Weft does not ship, that is another leaf and a policy
change - not a second `install(...)` in one app.

## The module convention: `core/audio`

The contract says how sound is played; an app still decides what sound exists. Put that in the app's
`core/audio` module (a leaf module, not a feature), so a feature never owns a path, a gain, or a mix
decision:

```
core/audio/
  Sfx.kt            // one WeftAudioCue constant per sound, named for the event
  SoundDirector.kt  // game or app events -> play/update/stop, and the loops a screen keeps
  AudioSettings.kt  // bus gains a settings screen writes through WeftAudioEngine.setBusGain
```

- **Cues are constants.** `object Sfx { val Tap = WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg")) }`.
  A feature names `Sfx.EngineIdle`; it never builds a path or a bus.
- **One director owns the loops.** A loop must be started once and updated from one place, or two
  screens fight over the same voice. The director keeps the handles (`val engineNote: WeftAudioHandle?`)
  and the screen only reports state to it.
- **Features read the capability.** A screen resolves `rememberWeftAudioEngine()`; a ViewModel
  resolves `WeftAudioEngine` from its graph. No feature imports a leaf package, and no feature imports
  `android.media.*` - `verifyWeftDependencies` guards the second half of that.
- **Assets live in one folder per module** (`compose/commonMain/resources/audio/*.ogg` for a shared
  resource tree, `assets/audio` on Android, the app bundle on Apple). One relative path works on every
  target, so a cue constant keeps working when the app gains a target.

Whether the app ships audio from `core/audio` or from the feature that owns the game is a product
choice; the invariant is that one module owns the cue table and the loops.

## Parameterised loops

A one-shot is played and forgotten. A loop is a voice the screen keeps and moves, because a driving
game's engine note is not a sound that plays - it is a sound that follows a number.

```kotlin
val engineNote = audio.play(Sfx.EngineIdle)          // WeftAudioCue(loop = true)
val tyreNoise  = audio.play(Sfx.TyreRoad)            // a second loop, quiet until it matters

// once per frame, from the director
engineNote.update(WeftAudioParameters(gain = throttle, rate = rpm / IDLE_RPM))
tyreNoise.update(WeftAudioParameters(gain = slip, rate = 1f + slip * 0.1f))
```

- **What a loop reports** is `gain` and `rate`, nothing else. Pitch follows rate on every platform
  player (they resample), which is exactly what makes a loop usable as an engine note: one recorded
  sample covers the whole RPM range.
- **Cross-fading is two loops, not one parameter.** Surface noise is a road loop and a gravel loop
  whose gains move in opposite directions; a siren is one loop whose rate sweeps. Do not add a
  "surface" parameter to the contract for this.
- **A loop is stopped, never abandoned.** `DisposableEffect` or the director's screen scope calls
  `handle.stop()`; a loop left running is a battery drain and a sound the next screen inherits.
  `WeftAudioEngine.suspend()` handles the host case (background, focus loss) for the whole app.
- **Missing audio is not a crash.** A target that cannot play reports `Failed(reason)` on the handle,
  so a screen keeps one code path and the director can log once and move on.

## Mixing and ducking

| Bus | Carries | Default gain (`weft-audio-system`) | Ducked by |
| --- | --- | --- | --- |
| `Ui` | taps, toggles, confirmations | `1.0` | nothing |
| `Sfx` | effects, engine and surface loops | `1.0` | `Voice` |
| `Music` | the soundtrack | `0.7` | `Voice`, a pause menu |
| `Voice` | speech, narration, a call | `1.0` | nothing |

- **A bus gain is app state.** `setBusGain` writes the value every screen reads, so a settings screen
  is the only writer and a game never re-sets it. Persisting it is the app's own choice
  (`core/settings`, a DataStore, `UserDefaults`, `localStorage`); the engine keeps the value for the
  runtime and across `suspend`/`resume`.
- **A duck is scoped, and scoped ducks beat boolean mute flags.** `duck(WeftAudioBus.Music)` returns a
  `WeftAudioDuck`; the caller releases it when the reason ends. Two ducks on one bus do not stack -
  the deepest active one wins - and releasing one leaves the other in force.
- **Ducking is what makes a voice line audible.** Play the line on `Voice`, duck `Music` to `0.35`
  (the contract's default), release on the line's end. Do not stop the soundtrack and restart it: a
  restart loses the play position and clicks.
- **Effective gain is `cue.gain * busGain * duck`.** An engine applies it to every live voice of the
  bus when either factor changes, so a settings change is audible immediately.

## Lifecycle

The engine owns the lifecycle, not the screens. This is the same division the game surface makes and
the reason a screen never calls a platform audio API:

| Event | What the engine does | What a screen does |
| --- | --- | --- |
| App leaves the foreground | `suspend("app")`: stops voices, remembers loops | nothing |
| Another app takes audio focus | `suspend("focusLost")` | show a resume affordance if the game matters |
| App returns | `resume()`: restarts the loops it held | nothing |
| Game pause | the screen calls `suspend()`/`resume()` itself | pause the engine with the game |
| Screen leaves | the director stops its loops | `stop()` on the handles it owns |
| Runtime ends | `dispose()` | nothing |

**A one-shot cut short is not replayed.** A loop is remembered and restarted, because a loop is
ambient; a bang that the player already heard being cut in half must not fire twice on resume.

**Silent mode and audio focus are platform promises, not app ones.** A target maps them to its own
mechanism and the app does not guess: Android games play on `STREAM_MUSIC` with `USAGE_GAME` and
respect focus, which is what the system mixer and the volume keys are for; an Apple app chooses
`AVAudioSession` category `.ambient` for a game that should honour the ring/silent switch (`.playback`
keeps playing through it, which is right for an audio-centric app and wrong for a game); the Web
cannot start audio before a user gesture.

## Target routes

Every route below uses platform APIs only. That is not a preference: `harness/dependency-policy.json`
has no audio library on the allowlist, and a third-party mixer would be a policy change plus a
cross-platform binary for every app that wants a tap sound.

| Target | Route in `weft-audio-system` | What a different leaf would add |
| --- | --- | --- |
| Android | `SoundPool` for `Ui`/`Sfx`/`Voice` (`play`, `setRate`, `setVolume`, `-1` for a loop) and `MediaPlayer` for `Music` (looping, `PlaybackParams.speed`), with `AudioManager` focus and `ActivityLifecycleCallbacks` for the host lifecycle | `AudioTrack`/`AudioEngine`/`Oboe` for a synthesised or spatialised bed |
| iOS | none: reports `Unavailable` | `AVAudioPlayer` for packaged assets (rate, loop, volume) or `AVAudioEngine` with `AVAudioUnitTimePitch` for independent pitch, and an `AVAudioSession` category chosen for the product |
| Desktop JVM | none: reports `Unavailable` | `javax.sound.sampled` `Clip` for WAV/AIFF (the JDK ships no MP3/OGG decoder), or a leaf that bundles one |
| Web (`wasmJs`) | none: reports `Unavailable` | WebAudio: `AudioContext` + `AudioBufferSourceNode` (`playbackRate`, loop, `GainNode`), resumed on a user gesture and suspended on `document.visibilitychange` |

`:weft-audio:system` publishes for all four targets so a shared composition root builds everywhere,
the same way `:weft-game:bevy` does. It plays **packaged assets only**: a `WeftAudioSource.Remote`
cue fails with a reason that names the limit, because streaming needs a download, a decoder cache, and
a buffering policy that belong in a leaf that says it does those things.

```kotlin
// Android app start, before the Weft runtime is built
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        initializeWeftAudio(this)
    }
}
```

Without that call the engine reports `Unavailable` naming `initializeWeftAudio(context)`, and `play`
fails honestly instead of throwing from a background thread.

Two limits belong to this leaf rather than to the contract: `SoundPool` cannot ramp gain, so
`fadeInMillis`/`fadeOutMillis` are applied as an instant change (a leaf built on `AudioTrack` or
`AVAudioEngine` honours the ramp), and the `Music` bus is one `MediaPlayer` per voice, which is enough
for a soundtrack and not a streamed, gapless score. Say which one a product actually needs before
promising either.

## Sound assets

- Use `assetkit` to fetch CC0 sounds instead of inventing placeholders; it is a dev-time CLI, never an
  app dependency.
- Ship OGG Vorbis on Android and the Web, and CAF or AAC where an Apple leaf needs it. Keep one
  recording per loop and let `rate` cover the range; that is what makes a single engine sample usable
  across an RPM sweep.
- Keep sounds short and mono for `Ui` and `Sfx` (`SoundPool` decodes into memory), and let `Music` be
  the one long file.
- Never put a token, a player identifier, or a credential in a URL a cue carries: an engine may log a
  source in diagnostics.

## Previewing and testing sound

A preview cannot open a device audio session, so a preview and a test install `WeftAudioRecordingEngine`:
the screen composes and behaves exactly as it does in the app, and the engine records the cues.

```kotlin
@Test
fun startingAStagePlaysTheTapAndStartsTheEngineLoop() {
    val audio = WeftAudioRecordingEngine()
    val weft = Weft { install(WeftAudioRecordingPlugin(audio)) }

    weft.get<WeftAudioEngine>().also { engine ->
        engine.play(Sfx.Tap)
        engine.play(Sfx.EngineIdle)
    }

    assertEquals(listOf(Sfx.Tap, Sfx.EngineIdle), audio.playedCues)
}
```

The recorder also answers mix questions: `busGain(bus)` includes active ducks, `duck(...).release()`
is observable, and `suspendReasons`/`resumeCount` show whether a screen paused the engine. A screen
that shows a sound toggle or a music slider is worth a preview of its own
(`WEFT_MISSING_COMPOSE_PREVIEW` applies to it like any other composable).

## Verification

~~~bash
./gradlew :weft-core:jvmTest :weft-audio:system:check
python3 scripts/weft.py verify
~~~

Compilation and unit tests do not prove that a device is audible. A game integration is not done until
the sound plays on a device with the screen off/on, the app backgrounded and resumed, a phone call
answered, and a media app taking focus - those are the cases a silent engine hides in.
