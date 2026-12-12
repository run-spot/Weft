# Game screens

The engine is one screen in a game. Around it sit the screens every game needs and none of them
share: a title, a stage list, a pause menu, a result with a rating, settings, and the touch controls
laid over the engine view. `docs/architecture/games.md` owns the engine contract and the bridge, and the `weft-game` skill owns
the HUD overlay; this page owns the screens around them, in Weft UI tokens, with the state shape that
connects them.

Evidence that this page was missing: grip-zero built a stage-select screen on the Compose side
(cards, stars, a recommended stage, progress records - 488 lines) while its Bevy runtime has no menu
or list UI at all beyond debug text. The patterns existed in one project, were missing in the other,
and neither came from the skill.

## The screen set

```
Title ──► Stage select ──► Play (engine + touch controls + HUD)
              ▲                 │  pause ──► Pause overlay (over the engine view)
              │                 │  finish ─► Result overlay ──► next stage / retry / stage select
              └─────────────────┴────────────────────────────────────────┘
```

- **Stage select** is a Weft screen, not an engine screen. It is a list of cards, it scrolls, and it
  works with no engine running.
- **Play** composes `WeftGameView(controller) { … }` and puts the HUD, the pause button, and the touch
  controls in the overlay slot, so they are ordinary Compose above the engine surface.
- **Pause** and **result** are overlays over the running (or paused) engine view, not new screens. The
  surface must not be recreated: a recreated Unity or Bevy player reloads the scene, so the game
  would restart instead of resuming.
- **Result** is the one place the engine reports into app state, and the stage list is the one place
  that reads it.

## State shape

Stage definitions and progress live in the app's `core/game` module (the `core/<capability>`
namespace), never in a feature and never in an engine:

```kotlin
@Serializable
data class Stage(
    val id: String,             // stable: "stage-04"; the record key
    val index: Int,             // order in the list
    val title: String,          // shown on the card
    val maxStars: Int = 3,      // rating scale of this stage
)

@Serializable
data class StageRecord(
    val stageId: String,
    val cleared: Boolean = false,
    val stars: Int = 0,
    val bestScore: Int = 0,
    val attempts: Int = 0,
    val lastPlayedAtEpochMillis: Long? = null,
)

@Serializable
data class GameProgress(
    val version: Int = 1,       // bump when the shape changes; migrate, never drop silently
    val records: Map<String, StageRecord> = emptyMap(),
) {
    fun record(stageId: String): StageRecord? = records[stageId]

    fun withResult(result: StageResult, playedAtEpochMillis: Long?): GameProgress {
        val previous = records[result.stageId] ?: StageRecord(result.stageId)
        val updated = previous.copy(
            cleared = previous.cleared || result.completed,
            stars = maxOf(previous.stars, result.stars),
            bestScore = maxOf(previous.bestScore, result.score),
            attempts = previous.attempts + 1,
            lastPlayedAtEpochMillis = playedAtEpochMillis ?: previous.lastPlayedAtEpochMillis,
        )
        return copy(records = records + (result.stageId to updated))
    }

    /** The stage list, in order, with the first stage always open and the rest behind a clear. */
    fun isUnlocked(stage: Stage, stages: List<Stage>): Boolean =
        stages.minByOrNull { it.index }?.id == stage.id ||
            records[stages.sortedBy { it.index }.previousOf(stage)?.id]?.cleared == true

    /**
     * What to recommend next: the first stage nobody has cleared, else the first stage whose rating
     * is not full, else null when every stage is cleared at its best.
     */
    fun recommendedNext(stages: List<Stage>): Stage? {
        val ordered = stages.sortedBy { it.index }
        return ordered.firstOrNull { records[it.id]?.cleared != true }
            ?: ordered.firstOrNull { (records[it.id]?.stars ?: 0) < it.maxStars }
    }
}

private fun List<Stage>.previousOf(stage: Stage): Stage? =
    getOrNull(indexOfFirst { it.id == stage.id } - 1)
```

**Where the records live.** One store in `core/game`, exposed as a `StateFlow`, so the stage list, the
result overlay, and a settings screen all read the same value:

```kotlin
interface GameProgressStore {
    val progress: StateFlow<GameProgress>
    suspend fun load()
    suspend fun record(result: StageResult, playedAtEpochMillis: Long?)
}
```

Persist it as one JSON document through a `core/storage` expect/actual - `SharedPreferences` on
Android, `NSUserDefaults` on Apple, a file under the app directory on Desktop, `localStorage` on the
Web - with `kotlinx.serialization` and the `version` field above. Do not add a storage library: none
is on the dependency-policy allowlist, and a progress document is a few hundred bytes.

**How the engine reports a result back to the list.** The bridge carries one JSON document, the same
way every other engine message travels (`WeftGameMessage`), and it is versioned because the game's
build and the app's build drift independently:

```kotlin
@Serializable
data class StageResult(
    val stageId: String,
    val score: Int,
    val stars: Int,             // 0..maxStars
    val completed: Boolean,
    val durationMillis: Long,
)

@Serializable
private data class StageResultMessage(
    val v: Int = 1,
    val type: String = "result",
    val stageId: String,
    val score: Int,
    val stars: Int,
    val completed: Boolean,
    val durationMillis: Long,
)

// In the play screen, one collector for the whole session:
LaunchedEffect(controller, stage) {
    controller.messages.collect { message ->
        if (message.target != "Session" || message.method != "result") return@collect
        val reported = json.decodeFromString<StageResultMessage>(message.payload)
        if (reported.v != 1 || reported.stageId != stage.id) return@collect   // ignore a stale run
        val result = StageResult(reported.stageId, reported.score, reported.stars,
            reported.completed, reported.durationMillis)
        store.record(result, nowEpochMillis())
        overlay = Overlay.Result(result)      // the list updates itself through the flow
    }
}

// Starting the run: the same channel, the other direction.
controller.sendMessage("Session", "start", json.encodeToString(StageStart(stageId = stage.id, seed = seed)))
```

The list never receives a result directly. It recomposes from `store.progress`, which means a result
that arrives after a rotation, or from a run the player left, is not lost and is not double counted:
`withResult` merges a record instead of replacing it, and the stage list shows `bestScore` and `stars`.

## Stage select

A `WeftScaffold` with a top bar and one `LazyColumn` of cards. Every value comes from the theme tokens;
the star row draws shapes rather than glyphs, so it follows the design system's colors.

```kotlin
@Composable
fun StageSelectScreen(
    stages: List<Stage>,
    progress: GameProgress,
    onStart: (Stage) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWeftTheme.current.colors
    val spacing = LocalWeftTheme.current.spacing
    val audio = rememberWeftAudioEngine()
    val recommended = progress.recommendedNext(stages)

    WeftScaffold(topBar = { WeftTopBar(title = "Stages", navigationIcon = { /* back */ }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.lg, end = spacing.lg, top = spacing.md, bottom = spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            items(stages.sortedBy { it.index }, key = { it.id }) { stage ->
                val record = progress.record(stage.id)
                val unlocked = progress.isUnlocked(stage, stages)
                StageCard(
                    stage = stage,
                    record = record,
                    unlocked = unlocked,
                    recommended = stage.id == recommended?.id,
                    onClick = {
                        audio.play(WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg")))
                        onStart(stage)
                    },
                )
            }
        }
    }
    // Padding carries the scaffold's insets, so the list clears the status bar and the gesture bar.
}

@Composable
private fun StageCard(
    stage: Stage,
    record: StageRecord?,
    unlocked: Boolean,
    recommended: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalWeftTheme.current.colors
    val spacing = LocalWeftTheme.current.spacing
    val shapes = LocalWeftTheme.current.shapes

    // The recommended card is a surface the list paints in the accent container; a card of its own
    // would need a color parameter the design system does not offer.
    WeftSurface(
        modifier = Modifier.fillMaxWidth(),
        color = if (recommended) colors.surfaceVariant else colors.surface,
        shape = shapes.medium,
    ) {
        WeftCard(onClick = if (unlocked) onClick else null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                StageNumber(stage.index + 1, enabled = unlocked)
                androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                    WeftText(stage.title, role = WeftTextRole.Title)
                    WeftText(
                        text = when {
                            !unlocked -> "Clear stage ${stage.index} to open this one"
                            record?.cleared == true -> "Best ${record.bestScore}"
                            else -> "Not cleared yet"
                        },
                        role = WeftTextRole.Caption,
                        color = if (unlocked) colors.onSurfaceVariant else colors.onDisabled,
                    )
                }
                StarRow(
                    stars = record?.stars ?: 0,
                    max = stage.maxStars,
                    color = if (unlocked) colors.primary else colors.onDisabled,
                    emptyColor = colors.disabledContainer,
                )
            }
        }
    }
}

/** One stage number in a shape of its own, so a locked stage is dimmed and an open one is not. */
@Composable
private fun StageNumber(number: Int, enabled: Boolean) {
    val colors = LocalWeftTheme.current.colors
    val shapes = LocalWeftTheme.current.shapes
    WeftSurface(
        color = if (enabled) colors.primary else colors.disabledContainer,
        shape = shapes.pill,
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            WeftText(
                text = number.toString(),
                role = WeftTextRole.Label,
                color = if (enabled) colors.onPrimary else colors.onDisabled,
            )
        }
    }
}

/** Stars as drawn shapes: `count` filled, `max - count` empty. No glyph, no provider asset. */
@Composable
fun StarRow(stars: Int, max: Int, color: Color, emptyColor: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(LocalWeftTheme.current.spacing.xxs)) {
        repeat(max) { index ->
            Canvas(Modifier.size(16.dp)) {
                val path = starPath(size.minDimension)
                drawPath(path, if (index < stars) color else emptyColor)
            }
        }
    }
}

@Preview
@Composable
private fun StageSelectScreenPreview() {
    WeftThemeProvider {
        StageSelectScreen(
            stages = previewStages,
            progress = GameProgress(
                records = mapOf(
                    "stage-01" to StageRecord("stage-01", cleared = true, stars = 3, bestScore = 4200),
                    "stage-02" to StageRecord("stage-02", cleared = true, stars = 1, bestScore = 1900),
                ),
            ),
            onStart = {},
            onBack = {},
        )
    }
}
```

Keep the preview's state deterministic: fixed stages, fixed records, no engine and no store. A preview
that reads a real store is not a preview.

## Pause overlay

The pause menu is composed **inside** `WeftGameView`'s overlay slot, over a scrim, and the engine is
paused through the controller. The surface stays in the tree, so resuming keeps the scene.

```kotlin
@Composable
fun PlayScreen(controller: WeftGameController, stage: Stage, onQuit: () -> Unit) {
    val colors = LocalWeftTheme.current.colors
    val spacing = LocalWeftTheme.current.spacing
    val shapes = LocalWeftTheme.current.shapes
    var paused by remember { mutableStateOf(false) }

    WeftGameView(controller, modifier = Modifier.fillMaxSize()) {
        // HUD
        Hud(controller, onPause = { paused = true; controller.pause() })

        if (paused) {
            // The scrim is the background token, not a hard-coded black: it follows a light theme.
            Box(
                Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.72f))
                    .clickable(enabled = false) {},   // swallow taps meant for the game
                contentAlignment = Alignment.Center,
            ) {
                WeftSurface(
                    modifier = Modifier.widthIn(max = 360.dp).padding(spacing.xl),
                    color = colors.surface,
                    shape = shapes.large,
                ) {
                    Column(
                        Modifier.padding(spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WeftText("Paused", role = WeftTextRole.Headline)
                        WeftButton("Resume", onClick = { paused = false; controller.resume() })
                        WeftButton("Restart", variant = WeftButtonVariant.Glass, onClick = {
                            controller.sendMessage("Session", "restart", "")
                            paused = false
                            controller.resume()
                        })
                        WeftButton("Quit", variant = WeftButtonVariant.Glass, onClick = onQuit)
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun PauseOverlayPreview() {
    WeftThemeProvider {
        // A preview installs a placeholder engine, never a player; see weft-game's preview rule.
        PlayScreenPreviewHost(initialOverlay = Overlay.Pause)
    }
}
```

- **Pause the engine first, then show the menu.** A menu drawn over a running game is a menu over a
  game that is still consuming frames - and on Android, still holding the audio focus.
- **Restart and quit leave the surface.** `sendMessage("Session", "restart", "")` lets the game reset
  its own world; recreating the player for a restart costs a scene load and its textures.
- **A pause menu ducks audio.** `audio.duck(WeftAudioBus.Sfx)` when it opens and release it on resume,
  so the menu is not fighting the engine note.

## Result overlay

The result is the rating screen the engine reports into, and the place the stage list learns what
happened. Stars come from thresholds the game and the app agree on; the app only presents them.

```kotlin
@Composable
fun ResultOverlay(
    result: StageResult,
    stage: Stage,
    previousBest: Int,
    hasNext: Boolean,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onStageSelect: () -> Unit,
) {
    val colors = LocalWeftTheme.current.colors
    val spacing = LocalWeftTheme.current.spacing
    val shapes = LocalWeftTheme.current.shapes
    val feedback = when {
        result.stars >= stage.maxStars -> "Perfect run"
        result.stars >= 2 -> "Clean run"
        result.completed -> "Finished"
        else -> "Try again"
    }
    val isNewBest = result.score > previousBest && previousBest > 0

    Box(
        Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.86f)),
        contentAlignment = Alignment.Center,
    ) {
        WeftSurface(Modifier.widthIn(max = 420.dp).padding(spacing.xl), color = colors.surface, shape = shapes.large) {
            Column(
                Modifier.padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                WeftText(stage.title, role = WeftTextRole.Caption, color = colors.onSurfaceVariant)
                WeftText(feedback, role = WeftTextRole.Headline)
                StarRow(result.stars, stage.maxStars, colors.primary, colors.disabledContainer)
                WeftText(result.score.toString(), role = WeftTextRole.Amount)
                if (isNewBest) WeftText("New best", role = WeftTextRole.Label, color = colors.success)
                Spacer(Modifier.height(spacing.md))
                if (hasNext && result.completed) {
                    WeftButton(if (result.stars > 0) "Next stage" else "Retry", onClick = onNext)
                } else {
                    WeftButton("Retry", onClick = onRetry)
                }
                WeftButton("Stage select", variant = WeftButtonVariant.Glass, onClick = onStageSelect)
            }
        }
    }
}

@Preview
@Composable
private fun ResultOverlayPreview() {
    WeftThemeProvider {
        ResultOverlay(
            result = StageResult("stage-03", score = 3150, stars = 2, completed = true, durationMillis = 41_000),
            stage = previewStages[2],
            previousBest = 2400,
            hasNext = true,
            onRetry = {},
            onNext = {},
            onStageSelect = {},
        )
    }
}
```

A run that ends without completing the stage is a result too (`completed = false`): show the stars it
earned, say "Try again", and still record the attempt, so the list can explain why a stage is open
without the player having cleared it.

## Touch controls

Three rules decide the shape: the controls are **zones**, not buttons; they track **every pointer in
the zone**; and they are **icon-only** - a control with a text label is a control the player reads
instead of driving.

```kotlin
enum class TouchLayout { SteeringLeft, SteeringRight }

/** Where the controls sit: inside the safe area, never under a notch or the gesture bar. */
@Composable
fun TouchControls(
    onSteer: (Float) -> Unit,       // -1 .. 1
    onThrottle: (Float) -> Unit,    // 0 .. 1
    onBrake: (Float) -> Unit,       // 0 .. 1
    layout: TouchLayout = TouchLayout.SteeringLeft,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalWeftTheme.current.spacing
    val steering = @Composable { m: Modifier -> SteeringPad(onSteer, m) }
    val pedals = @Composable { m: Modifier -> PedalStack(onThrottle, onBrake, m) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        // Handedness is a layout choice, not two implementations.
        if (layout == TouchLayout.SteeringLeft) {
            Box(Modifier.weight(1.4f)) { steering(Modifier.fillMaxSize()) }
            Box(Modifier.weight(1f)) { pedals(Modifier.fillMaxSize()) }
        } else {
            Box(Modifier.weight(1f)) { pedals(Modifier.fillMaxSize()) }
            Box(Modifier.weight(1.4f)) { steering(Modifier.fillMaxSize()) }
        }
    }
}

/**
 * Analog steering: the mean horizontal position of every pointer held inside the pad, so a thumb
 * sliding across it steers smoothly and a second thumb does not jump the wheel.
 */
@Composable
private fun SteeringPad(onSteer: (Float) -> Unit, modifier: Modifier = Modifier) {
    var pressed by remember { mutableStateOf(false) }
    val colors = LocalWeftTheme.current.colors
    val shapes = LocalWeftTheme.current.shapes

    Box(
        modifier = modifier
            .clip(shapes.large)
            .background(colors.surface.copy(alpha = if (pressed) 0.28f else 0.16f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val held = event.changes.filter { it.pressed }
                        pressed = held.isNotEmpty()
                        val value = if (held.isEmpty()) {
                            0f
                        } else {
                            val mean = held.map { it.position.x }.average().toFloat()
                            (mean / size.width * 2f - 1f).coerceIn(-1f, 1f)
                        }
                        onSteer(value)
                        held.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        SteeringChevrons(active = pressed, color = colors.onSurface.copy(alpha = 0.7f))
    }
}

/** Throttle above brake: two vertical zones, each reporting its own pressure as a `0..1` value. */
@Composable
private fun PedalStack(onThrottle: (Float) -> Unit, onBrake: (Float) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LocalWeftTheme.current.spacing.sm)) {
        PedalZone(onThrottle, Modifier.weight(1f), up = true)
        PedalZone(onBrake, Modifier.weight(1f), up = false)
    }
}

@Composable
private fun PedalZone(onValue: (Float) -> Unit, modifier: Modifier, up: Boolean) {
    var pressed by remember { mutableStateOf(false) }
    val colors = LocalWeftTheme.current.colors
    val shapes = LocalWeftTheme.current.shapes

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.medium)
            .background(colors.surface.copy(alpha = if (pressed) 0.32f else 0.16f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val held = event.changes.filter { it.pressed }
                        pressed = held.isNotEmpty()
                        // How far into the zone the finger is: full at the far edge, so a pedal is a
                        // pressure reading and not an on/off button.
                        val value = if (held.isEmpty()) 0f else {
                            val y = held.map { it.position.y }.average().toFloat() / size.height
                            (if (up) 1f - y else y).coerceIn(0f, 1f)
                        }
                        onValue(value)
                        held.forEach { it.consume() }
                    }
                }
            },
    ) { /* Chevron drawn by PedalArrow, no text label */ }
}

@Preview
@Composable
private fun TouchControlsPreview() {
    WeftThemeProvider {
        Box(Modifier.fillMaxSize().background(LocalWeftTheme.current.colors.background)) {
            TouchControls(onSteer = {}, onThrottle = {}, onBrake = {}, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}
```

- **Consume the pointers the zone handles** (`it.consume()`), or the Compose gesture system will also
  treat the press as a tap and a clickable HUD behind the controls can fire.
- **Never place a control under the engine surface's own view.** On Android and iOS the Compose
  overlay is above the engine view; on Desktop and Web the engine's view is a platform view above
  Compose, so controls that must sit over the game belong in the engine build there (see
  [Game engines](games.md)).
- **Pressed state is a token alpha, not a new color.** A control that flashes a hard-coded colour
  breaks the dark scheme and the design system's contrast.
- **Two fingerprints, one zone.** Tracking every pointer in the pad is what makes a two-thumb hold
  behave; tracking only the first down pointer makes the second thumb look like a lift.
- **Handedness is one `Row` order.** Do not build two control sets; a settings toggle picks
  `TouchLayout`, and the layout answers.

## Sound on these screens

A tap, a rating fanfare, and an engine loop are the three cases a game screen actually needs, and
they go through the audio capability (`docs/architecture/audio.md`) with the same one-engine rule:

```kotlin
val audio = rememberWeftAudioEngine()
audio.play(Sfx.Tap)                                    // a one-shot on the Ui bus
val note = audio.play(Sfx.EngineIdle)                  // a loop the director moves
note.update(WeftAudioParameters(gain = throttle, rate = rpm / IDLE_RPM))
val duck = audio.duck(WeftAudioBus.Music)              // while a tutorial line plays
duck.release(fadeMillis = 300)
```

The screens above never branch on a platform: a target that cannot play reports `Failed(reason)` on
the handle, and the screen keeps working in silence.

## Previews and tests

- Every screen composable on this page carries `@Preview` with deterministic sample state
  (`WEFT_MISSING_COMPOSE_PREVIEW` fails the build otherwise). A play screen previews against a
  placeholder engine, never a real player - install a fake `WeftGameEngine` whose renderer draws a
  solid box and whose controller starts in `Running`.
- Preview a stage list in three states: all new, mid-progress with a recommended stage, and fully
  cleared. These are the states a reviewer cannot reach by hand quickly, and the three the layout
  breaks in.
- Test the state shape, not the layout: `GameProgress.withResult` (best score kept, attempts counted,
  a second result never lowers a rating), `isUnlocked` (first stage open, the rest behind a clear),
  and `recommendedNext` (first uncleared, then first under-rated, then null).
- Test the result bridge with a fake controller message: a `result` payload for another stage must be
  ignored, a stale `v` must be ignored, and the same result reported twice must count one attempt.

## Verification

~~~bash
./gradlew :weft-core:jvmTest :weft-game:unity:jvmTest :weft-game:bevy:jvmTest
./gradlew verifyWeftGameLayout
./scripts/verify.sh
~~~

Following this page and `docs/architecture/games.md` is enough for a new game to build stage select,
pause, result, and touch controls without copying another project. Compilation and previews still do
not prove the controls feel right: a game integration is not done until a player drives it on a device
with a thumb, in both handedness settings, with the status bar and gesture area in place.
