---
name: weft-performance
description: "Scheduling heavy work inside a frame budget, designing a screen's loading, empty, and error states, and measuring the result: WeftFrameBudget staged initialization, WeftScreenState and WeftScreenStateHost, the design-system skeleton and loading overlay, WeftPerfReport worst-frame and long-task capture, and the measurable targets a screen must meet. Use whenever an app freezes at startup or a transition, whenever a screen waits on data, media, an engine, or a database, and whenever someone reports jank, a hang, or a spinner that never stops."
---

# Weft performance and screen states

A screen that freezes is doing its work in the wrong place, and a screen that shows nothing while it
works has not designed its wait. This skill covers the three contracts that fix both in `:weft-core`
— read [performance architecture](../../docs/architecture/performance.md) for the full reference and
[weft-ui](../weft-ui/SKILL.md) for the components a screen draws.

## Audit a startup or a transition

Find the burst before splitting it. In the screen or initializer, look for:

- work done directly in composition or in a `LaunchedEffect(Unit)` body: opening a database,
  decoding images, parsing a payload, building a scene, warming a cache;
- a `runBlocking`, `Dispatchers.Main` loop, or a synchronous file read on the path to the first frame;
- a list bound in one pass (`items.forEach { decode(it) }`) or a grid whose thumbnails all load at once;
- an engine or map surface created before the screen draws anything.

Each of those is a unit. Name it the way a developer would say it out loud — "open trips database",
"decode covers", "build scene" — because the label is what a report and a loading label show.

## Split the work

Queue the units on a `WeftFrameBudget` instead of running them in sequence:

```kotlin
val budget = rememberWeftFrameBudget()   // cancels on dispose, yields to the frame clock

budget.submit(
    label = "open trips database",
    priority = WeftWorkPriority.CriticalForFirstFrame,
    costHint = WeftCostHint.Heavy,
) { database = openTripsDatabase() }

budget.submit("decode covers", costHint = WeftCostHint.Medium) { covers = decodeCovers() }
```

Rules that keep the budget meaningful:

- **First frame first.** What the first frame needs runs as `CriticalForFirstFrame`; everything else
  is `Deferrable` and yields to it.
- **Heavy work leaves the frame.** A unit at or above tens of milliseconds is `Heavy`, which runs on a
  background dispatcher one unit at a time. A frame callback that blocks is not a budget.
- **Budget per frame, not per screen.** Leave the default 6 ms (a third of a 60 Hz frame) unless the
  screen measured otherwise; a 120 Hz app passes 4.
- **One budget per screen or initializer.** Cancellation is terminal; create the budget where the
  screen lives, not in a singleton.
- **Say the stage.** Bind `budget.progress` to `WeftScreenState.Loading(progress.fraction, progress.currentLabel)`
  so the wait shows what is happening rather than a bare spinner.

## Design the wait

Every screen has five states, and the host draws all of them from one model:

```kotlin
var state: WeftScreenState by remember { mutableStateOf<WeftScreenState>(WeftScreenState.Loading()) }

WeftScreenStateHost(
    state = state,
    skeleton = { TripListSkeleton() },          // cold entry: same shape as the loaded list
    onContentFailure = { snackbar.show(it.message) },  // refresh failure keeps the content
    content = { TripList(trips) },
)
```

| Decide | Rule |
| --- | --- |
| Skeleton or overlay | Nothing drawn yet → skeleton shaped like the loaded layout. Content already drawn → overlay. A skeleton that does not match the loaded layout makes the arrival jump. |
| Show timing | A wait shorter than 300 ms draws nothing; an overlay that showed stays 400 ms. `WeftScreenStateHost` applies both. |
| Empty state | Say why it is empty and offer the action that fills it: `WeftScreenState.Empty("No trips recorded", icon = WeftIcons.Calendar, action = WeftStateAction("Record a drive") { … })`. |
| Error state | `WeftScreenState.Failed(kind = WeftFailureKind.Offline, message = "…", retry = …)`. Offline keeps the retry; a server failure may say to try later; an engine that cannot run on this target gets the reason and no retry. |
| Failure after content | Do not erase what the reader was reading: pass `onContentFailure` and show a snackbar or banner. |
| Reduced motion | Set `WeftDesignSystemConfig.reduceMotion` from the platform setting; skeletons stop pulsing and indicators stop spinning. |

Copy: a loading label says what is happening ("Preparing your downloads"), an empty state says why
and what next, and a failure says what failed in the reader's words. Do not put a spinner in front of
a screen that could show its frame immediately.

## Measure the result

Averages hide the frames a reader feels. Record a report in debug builds and read it worst-first:

```kotlin
val report = remember { WeftPerfReport() }
LaunchedEffect(Unit) {
    report.recording = true
    report.mark("process-start")
}
withFrameNanos { report.frame(it, label = "trip list") }
```

| Target | Value |
| --- | --- |
| First interactive frame after staged init | at most two frame budgets of queued work |
| Worst frame during a transition | at most 16.6 ms at 60 Hz, 8.3 ms at 120 Hz |
| Long main-thread task | none at or above 50 ms (`WeftPerfReport.longTask`) |

Read `snapshot()` in this order: `worstFrameMillis`, then `longTasks`, then `p95`/`p99`, and only
then `meanFrameMillis`. When `worstFrameAvailable` is `false`, the source only reported averages — the
Bevy leaf reports at 2 Hz through `recordEngineStats`, so a single slow engine frame is not in the
number and the report says so instead of inventing one.

## Verify before reporting

- [ ] `./scripts/verify.sh` passes (English-only repository, docs, skills, links).
- [ ] `./gradlew verify` passes; every `:weft-designsystem:*` leaf implements the state members.
- [ ] The screen's `@Preview` covers `Loading`, `Empty`, `Failed`, and `Ready`.
- [ ] The demo or a device shows the skeleton matching the loaded layout with no jump.
- [ ] A recorded report's `summary()` is attached when reporting a performance result, and it names
      the worst frame and the long task that caused it.
