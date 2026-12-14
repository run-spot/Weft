# Performance, screen states, and loading

A Weft screen has two jobs that look like one: it must draw its first frame quickly, and it must say
what it is doing while it cannot draw yet. This document covers the contracts that make both jobs
shared rather than per-screen: [`WeftFrameBudget`](#weftframebudget), [`WeftScreenState`](#weftscreenstate),
the [design-system state components](#state-components), and [`WeftPerfReport`](#weftperfreport).

All three live in `:weft-core` — `run.thespot.weft.core.performance` and
`run.thespot.weft.core.designsystem` — so an app depends on one library and no new module. The design
system contract grew three members to draw them (`reduceMotion`, `loadingOverlay`, and the `stateView`
overload with an icon); a member addition is a minor release.

## WeftFrameBudget

Heavy initialization is what freezes a first frame: opening a database, warming a cache, decoding
thumbnails, building a scene. The same work spread across frames is invisible, but every screen that
splits it by hand writes a different chain of `LaunchedEffect`s.

`WeftFrameBudget` is the split, once. Units are queued and the scheduler runs only as many as fit in
a frame's slice, then waits for the next frame:

```kotlin
@Composable
fun TripListScreen() {
    val budget = rememberWeftFrameBudget()
    var state by remember { mutableStateOf<WeftScreenState>(WeftScreenState.Loading()) }

    LaunchedEffect(Unit) {
        budget.submit(
            label = "open trips database",
            priority = WeftWorkPriority.CriticalForFirstFrame,
            costHint = WeftCostHint.Heavy,
        ) {
            database = openTripsDatabase()
        }
        budget.submit("decode covers", costHint = WeftCostHint.Medium) { decodeCovers() }
        budget.progress.collect { progress ->
            state = if (progress.isComplete) WeftScreenState.Ready else {
                WeftScreenState.Loading(progress.fraction, progress.currentLabel)
            }
        }
    }

    WeftScreenStateHost(state = state, content = { TripList(trips) })
}
```

| Decision | Behaviour |
| --- | --- |
| Budget per frame | `frameBudgetMillis`, 6 ms by default: a third of a 60 Hz frame, leaving composition, layout, and drawing their share. A 120 Hz screen passes 4. |
| Yield | Between batches the scheduler re-enters the composition's `MonotonicFrameClock`, so the next frame draws before more work runs. |
| Priority | `CriticalForFirstFrame` runs before every `Deferrable` unit; within a priority, submission order holds. |
| Lanes | A unit hinted `Heavy` runs on a background dispatcher, one at a time; every other unit runs inside the frame slice. A frame callback never blocks on heavy work. |
| No clock | Outside a composition the budget separates batches with `delay(frameBudgetMillis)` and reports `WeftBudgetSource.TimeSliced`. |
| Cancellation | A screen that leaves calls `cancel()` (or uses `rememberWeftFrameBudget`, which cancels on dispose). Queued units do not run, a running unit is cancelled, and the counters stay where they stopped with `WeftBudgetSource.Cancelled`. |
| Progress | `WeftBudgetProgress` carries `completed`, `total`, `currentLabel`, `elapsedMillis`, `source`, and `fraction`. Counts are units, not bytes, so a bar built from `fraction` advances once per unit. |

Targets a screen should meet, and how to check them:

| Target | Value | How to check |
| --- | --- | --- |
| First frame after staged init starts | at most two frame budgets of queued work before content | `WeftPerfReport` marks `process-start` and `first-frame`, then `snapshot()` |
| A single frame during a transition | at most 16.6 ms at 60 Hz, 8.3 ms at 120 Hz | `worstFrameMillis` from `WeftPerfReport` while the transition runs |
| A long main-thread task | no task at or above 50 ms | `WeftPerfReport.longTask` with a label on every task the app runs |

Platform notes: Android reads the frame clock from the Compose recomposer (Choreographer), iOS from
the Compose display link, Desktop from the window's recomposer clock (a hidden window stops ticking,
which is what the time-sliced fallback covers), and Web from the browser's animation frames (a
background tab drops to about 1 Hz).

## WeftScreenState

One model describes what a screen shows, whatever produced the wait:

| State | Meaning |
| --- | --- |
| `Idle` | Nothing requested yet; draw the content area with no wait. |
| `Loading(progress, message)` | Work is on its way. `progress = null` is indeterminate, not zero. |
| `Ready` | Content is drawn. |
| `Empty(title, body, icon, action)` | Nothing to show, and that is normal; offers the way to create the first item. |
| `Failed(kind, message, detail, retry)` | The content could not be shown; `kind` is `Offline`, `Server`, or `Unknown`. |

`WeftScreenStateHost` renders the model so no screen re-implements the branches. It owns five
decisions:

1. A wait shorter than `WeftStateTiming.ShowDelayMillis` (300 ms) draws nothing: a spinner that
   appears and leaves inside two frames is worse than the wait it described.
2. A wait that did show keeps its indicator for `WeftStateTiming.MinimumOverlayMillis` (400 ms), so
   content does not replace a progress bar in the same frame it reached 100%.
3. A cold entry shows the `skeleton` slot; a refresh over content that is already drawn shows the
   loading overlay instead, because the reader keeps what they were reading.
4. `Empty` is drawn instead of content.
5. A `Failed` state that arrives after content was drawn does not erase the content when
   `onContentFailure` is provided: the screen keeps the content and reports the failure, which it
   shows as a snackbar or a banner. Without the callback the failure replaces the content.

The host is a polite live region, so a state change is announced to a screen reader without stealing
focus.

The two existing models map into it rather than being replaced: `WeftGameState.toScreenState()` maps
an engine's lifecycle (`Initializing`/`Loading` → `Loading`, `Running`/`Paused` → `Ready`, `Error` and
`Unsupported` → `Failed` with no retry), and `WeftWebLoadingState.toScreenState()` does the same for a
page load in `:weft-webview`.

## State components

| Need | Component | Notes |
| --- | --- | --- |
| Placeholder while content loads | `WeftSkeleton(Modifier)` | Size it to the loaded layout so nothing jumps when data arrives. Stops pulsing when `reduceMotion` is set. |
| Empty state | `WeftStateView(title, icon = …)` | Icon above the title, one or two actions; the primary action creates the first item. |
| Error state | `WeftStateView(title, icon = …)` | Say what failed and offer the retry; `WeftScreenStateHost` adds the failure kind's icon. |
| Refresh overlay | `WeftLoadingOverlay(visible, progress, message) { content() }` | Determinate when `progress` is a number, indeterminate when `null`; dims with `WeftStateTiming.OverlayScrimAlpha`. |
| All of the above from one state | `WeftScreenStateHost` | Chooses skeleton, overlay, empty, or error from `WeftScreenState`. |

Copy guidance: say what is happening and what the reader can do. "Preparing your downloads" is a
label; "Loading…" is not. An empty state says why it is empty ("No trips recorded yet") and offers
the action that fills it ("Record a drive"). A failure says what failed in the reader's words and
offers a retry only when retrying can help — an engine with no runtime on this target gets the
reason and no retry.

Reduced motion: Compose publishes no portable signal, so the app reads the platform setting and sets
`WeftDesignSystemConfig.reduceMotion`. Skeletons hold a fixed alpha and indeterminate indicators stop
spinning; shapes, layout, and state-change timing stay the same.

## WeftPerfReport

An average hides what a reader feels. `WeftPerfReport` keeps individual frame times in a ring buffer
and answers the questions that lead to a fix:

```kotlin
val report = remember { WeftPerfReport() }
LaunchedEffect(Unit) {
    report.recording = true
    report.mark("process-start")
}
withFrameNanos { frameTimeNanos -> report.frame(frameTimeNanos, label = "trip list") }
```

| API | Meaning |
| --- | --- |
| `recording` | Off by default. While off, `frame`, `longTask`, and `recordEngineSample` return before touching the buffer, and the buffer is not allocated until recording starts. |
| `frame(frameTimeNanos, label)` | One drawn frame, attributed to the work that was running. |
| `longTask(label, durationNanos)` | Work that held the main thread; kept only at or above the threshold (50 ms by default). |
| `mark(name)` | A point in time (`process-start`, `first-frame`, `interactive`); kept even when frames are not recorded. |
| `recordEngineSample(framesPerSecond, frameCount)` | A rate an engine reports for a window of its own frames. |
| `snapshot()` | Worst frame, mean, p50/p95/p99, long tasks, marks, engine samples, and the sources the numbers came from. |
| `summary()` | One log-friendly report to attach to a bug report. |

Read a report in this order: worst frame, then long tasks, then percentiles, and only then the mean.
The mean is the number that looked healthy while the screen froze.

`worstFrameAvailable` is part of the snapshot for a reason: an engine that reports a window average
cannot say which of its frames was slowest. `:weft-game:bevy` feeds `BevyFrameStats` into the report
through `recordEngineStats`, which records a `Sampled` sample and leaves `worstFrameAvailable = false`.
The Bevy runtime reports at 2 Hz, so a single 300 ms frame disappears into the average; real engine
frame times need the runtime's next version.

## Checklist for a new screen

- [ ] Heavy work goes through `WeftFrameBudget` with a label and a cost hint, not one blocking burst.
- [ ] The screen has one `WeftScreenState`; loading, empty, error, and content all read from it.
- [ ] A cold entry draws a skeleton shaped like the loaded layout; a refresh draws the overlay.
- [ ] The empty state offers the action that fills it; the error state offers a retry only if one helps.
- [ ] `WeftDesignSystemConfig.reduceMotion` follows the platform setting.
- [ ] Debug builds record a `WeftPerfReport` with `process-start` and `first-frame` marks.
