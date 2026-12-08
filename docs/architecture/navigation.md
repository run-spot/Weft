# Navigation 3 and transition policy

Weft apps use JetBrains Navigation 3 (`nav3`) as the only navigation library. The `:weft-navigation` artifact owns Weft's host, feature contract, controller, route serialization configuration, and default transitions. Features contribute their own entries, and the app composition root aggregates them with Koin, so a new feature module never edits the navigation host.

## Required stack

| Responsibility | Coordinate |
| --- | --- |
| Host and display | `org.jetbrains.androidx.navigation3:navigation3-ui` |
| Keys, entries, back stack | `androidx.navigation3:navigation3-runtime` |
| ViewModel store decorator | `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3` |
| Predictive-back gesture types | `org.jetbrains.androidx.navigationevent:navigationevent-compose` |
| Saved-state configuration | `androidx.savedstate:savedstate` |
| Weft host and defaults | `run.thespot.weft:weft-navigation` |

The navigation coordinates are part of the required app stack in [`harness/dependency-policy.json`](../../harness/dependency-policy.json); a feature module declares the Navigation 3 artifacts it uses directly, and the presentation module also declares `weft-navigation`. Compose Navigation (`androidx.navigation:navigation-compose`), Voyager, Decompose, and app-owned back-stack libraries are not approved alternatives.

Measured together on 2026-12-03: Kotlin 2.4.21, Compose Multiplatform 1.12.1, Navigation 3 1.2.0, Lifecycle 2.11.0-rc01, NavigationEvent 1.1.0, SavedState 1.4.0, Koin 4.2.2, and the Koin Compiler Plugin 1.2.1. `lifecycle-viewmodel-navigation3` publishes Apple artifacts only from the 2.11 line; 2.10.0 ships common metadata and Android alone, which breaks the common metadata build once the iOS targets are enabled. Treat the tuple as supported only while both CI `verify` jobs compile the Android and Apple targets.

## Feature module: route keys plus one `@Factory` entry

A feature module declares serializable route keys and one `WeftNavEntry` implementation. The implementation is annotated with Koin's `@Factory(binds = [WeftNavEntry::class])`, takes the dependencies its screens need through the constructor, and registers its entries into the supplied `EntryProviderScope<NavKey>`:

```kotlin
@Serializable
data object RecordsRoute : NavKey

@Serializable
data class RecordDetailRoute(val sessionId: String) : NavKey

fun EntryProviderScope<NavKey>.recordsEntry(
    onBack: () -> Unit,
    onOpenRecord: (String) -> Unit,
    viewModel: RecordsViewModel,
) {
    addEntryProvider(clazz = RecordsRoute::class, metadata = emptyMap()) { _: RecordsRoute ->
        RecordsScreen(
            viewModel = viewModel,
            onBack = onBack,
            onOpenRecord = { id -> onOpenRecord(id) },
        )
    }
    addEntryProvider(clazz = RecordDetailRoute::class, metadata = emptyMap()) { route: RecordDetailRoute ->
        RecordDetailScreen(
            viewModel = viewModel,
            sessionId = route.sessionId,
            onBack = onBack,
        )
    }
}

@Factory(binds = [WeftNavEntry::class])
class RecordsNavEntry(
    private val viewModel: RecordsViewModel,
    private val navigator: WeftNavController,
) : WeftNavEntry {
    override val routes: List<WeftNavRoute<out NavKey>> =
        listOf(weftNavRoute<RecordsRoute>(), weftNavRoute<RecordDetailRoute>())

    override fun install(scope: EntryProviderScope<NavKey>) {
        scope.recordsEntry(
            onBack = { navigator.pop() },
            onOpenRecord = { id -> navigator.push(RecordDetailRoute(id)) },
            viewModel = viewModel,
        )
    }
}
```

`WeftNavEntry.routes` pairs each route class with its generated serializer and feeds the polymorphic `NavKey` serializers module, so route registration is a feature-owned concern too. `weftNavRoute<T>()` derives both from the `@Serializable` key. A parameterized route is registered by its class (`addEntryProvider(clazz = ...)`), which is how Navigation 3 resolves keys restored from saved state.

## App composition root: collect every entry with `getAll()`

The presentation module owns the host call and nothing feature-specific:

```kotlin
@Composable
fun AppNavigation() {
    val koin = getKoin()
    // Resolve once: a new list identity rebuilds the host configuration and its saved back stack.
    val entries: List<WeftNavEntry> = remember(koin) { koin.getAll() }
    val controller: WeftNavController = remember(koin) { koin.get() }

    WeftNavHost(
        entries = entries,
        startRoute = HomeRoute,
        controller = controller,
    )
}
```

`WeftNavHost` builds `SavedStateConfiguration` from `entries.flatMap { it.routes }`, remembers a `NavBackStack`, applies the saveable-state and ViewModel-store decorators, and renders `NavDisplay`. Adding a feature is adding its module, its `@Factory` entry, and its dependency edge to the app; the host file stays unchanged. An app with no entries fails at configuration time instead of losing routes after process death.

The controller is registered in the app graph (`@Single class AppNavigator : WeftNavController()` or a definition) and attached to the host back stack for the host's lifetime. Feature entries receive it by constructor injection, so navigation stays testable with a fake controller and no composition.

## Transitions

`WeftNavTransitions` is the RunTheSpot transition set, now the Weft default:

- `WIDTH_OFFSET_PERCENT = 0.05f` — a 5% horizontal slide combined with a fade.
- Push: enter from the slightly right offset with `fadeIn`; exit toward the slightly left offset with `fadeOut`.
- Pop: enter from the slightly left offset; exit toward the slightly right offset.
- Equal initial and target scenes resolve to `EnterTransition.None togetherWith ExitTransition.None`.
- `WeftNavTransitions.push`, `pop`, and `predictivePop(initialState, targetState, swipeEdge)` are the pure specs; `pushSpec`, `popSpec`, and `predictivePopSpec` are the `NavDisplay` callbacks.

Predictive back is platform-specific through `weftPlatformPredictivePopTransitionSpec()`:

- **Apple:** `androidx.navigation3.ui.defaultPredictivePopTransitionSpec()`, the iOS edge-swipe animation Navigation 3 ships.
- **Android:** `WeftNavTransitions.predictivePopSpec`, which keeps the Weft pop motion while receiving `@NavigationEvent.SwipeEdge` from the system gesture.

`WeftNavHost` uses these defaults. An app overrides `transitionSpec`, `popTransitionSpec`, or `predictivePopTransitionSpec` only with a recorded design decision.

## Observing the host: back stack and attach state

Apps that need the stack shape instead of only its top route read `WeftNavController`'s two streams:

- `backStack: StateFlow<List<NavKey>>` — the attached stack, bottom first, or an empty list when no host is attached. It emits on attach, detach, and every mutation, including the host's own back handling.
- `attached: StateFlow<Boolean>` — whether a host's stack is currently attached.
- `awaitAttached(timeoutMillis = 5_000L)` — suspends until a host attaches and returns `true`, or returns `false` when the wait runs out. The default stays above the 4,000 ms a deep-link handler waits before it holds a link, so the handler's own timeout still wins.

`backStack` publishes an immutable copy at each change, so reading or holding the value cannot mutate the host. A custom host that edits its stack without going through the controller calls `public fun publishBackStack(routes: List<NavKey>)` with its actual stack, bottom first. That call also writes `currentRoute`: `currentRoute` is what an app reports as the visible screen (for example `weft-analytics`' `WeftNavScreenTracker`, which observes it with `snapshotFlow`), so publishing a list that is not on screen reports a screen that is not there.

`currentRoute` therefore stays Compose state (`mutableStateOf`), not a `StateFlow` derived from `backStack`. `snapshotFlow` observes snapshot state only; a `StateFlow` delegate would compile but silently stop screen tracking. `WeftNavHost` publishes through `snapshotFlow { backStack.toList() }` and keeps its `SideEffect` synchronization as a fallback, so system back reaches `currentRoute` and `backStack` in the same frame.

Before this API, callers waited for host readiness by polling `backStackSize()` (`weft-share` polled it every 25 ms). `attached` and `awaitAttached` replace that polling; the two are not the same event as a non-empty stack, because a custom host may attach an empty stack.

## Interceptors: refusing or redirecting a request

`WeftNavController` forwards every `push`, `replaceAll`, and `replaceCurrent` through the `WeftNavInterceptor` list it was constructed with, before the stack changes. An app uses this for conditions it already owns and can answer without suspending: a signed-out session, onboarding that is not finished, a locked vault, a feature the build disabled. `WeftNavController()` (no interceptors) behaves exactly as before.

| | `WeftNavInterceptor` (`:weft-navigation`) | `WeftDeepLinkGuard` (`:weft-share`) |
| --- | --- | --- |
| When | before every `push` / `replaceAll` / `replaceCurrent` | after a deep link resolves to a route |
| Nature | synchronous, on the caller's thread | `suspend` (storage, prompts) |
| Answer | `Allow` / `Redirect` / `Refuse` | `Allow` / `Hold` / `Block` |
| Resume | none — the app keeps the route in its own field and retries | `Hold` resumes with `resume()` |
| Scope | every request, including a catalog tap | external links only |

An interceptor returns one of three answers. `Allow` lets the route enter the stack. `Refuse(reason)` drops the request; `reason` is a stable, low-cardinality code (`vault_locked`, `signed_out`, `feature_disabled`, `interceptor_loop`), not user-facing text. `Redirect(route, origin = Host)` navigates to `route` instead; the original request is dropped, not queued.

Rules the controller enforces:

1. **Attach first.** A request issued before a host attaches is ignored before any interceptor runs, and it does not write `lastRefusal`.
2. **List order, first veto wins.** With `listOf(A, B)`, `A` runs first; if it refuses or redirects, `B` is not called.
3. **A redirect is re-checked.** The target runs through the same chain from the start with the redirect's `origin` (`Host` by default), so an interceptor that also guards the replacement still applies.
4. **The stack changes once.** The chain resolves the final route first; `backStack`, `currentRoute`, and the `backStack` stream then move exactly once. Intermediate redirect targets are never published, so `WeftNavScreenTracker` records no waypoint screens.
5. **`pop` is not a request.** Interceptors do not run and `lastRefusal` is untouched. A back confirmation belongs in `WeftNavHost(onBack = ...)`.
6. **Bounded redirects.** At most 8 redirects are followed; the 9th ends the request as `Refused("interceptor_loop")` with the stack unchanged, so an app bug is observable instead of looping.

`WeftNavController.lastRefusal` is Compose state (`mutableStateOf`, `private set`) that records the outcome of the last request: `null` when it passed unchanged, `WeftNavRefusal.Refused(route, reason, origin)` when an interceptor refused it, and `WeftNavRefusal.Redirected(from, to, origin)` when a redirect replaced it. Every request rewrites it, so a banner reads the outcome of the request it just made; `detach` of the attached host clears it, because the record belongs to a stack that no longer exists. There is no clear API of its own — an app dismisses its banner in its own UI state.

An interceptor must not block, suspend, throw for a condition it can answer, or call back into the controller (`push`, `pop`, `replaceAll`, `replaceCurrent`). A thrown exception reaches the caller and leaves the stack unchanged. Conditions that need to wait (a prompt, a network call) belong in `weft-share`'s guard for links, or in the screen holding the route.

```kotlin
@Single
class SessionInterceptor(private val session: Session) : WeftNavInterceptor {
    override fun intercept(route: NavKey, origin: WeftNavOrigin): WeftNavInterception =
        when {
            route !is RecordDetailRoute -> WeftNavInterception.Allow
            session.isSignedIn -> WeftNavInterception.Allow
            else -> WeftNavInterception.Redirect(SignInRoute)
        }
}

val controller = WeftNavController(listOf(SessionInterceptor(session)))
```

The 1-argument operations stay and pass `WeftNavOrigin.Feature`; the origin-taking overloads exist for callers that know better (`weft-share` passes `DeepLink`). The no-argument constructor stays for subclasses such as `demo`'s `DemoNavigator`, and the new JVM signatures are pinned by `WeftNavBinarySurfaceTest` in `jvmTest` because the repository has no binary-compatibility-validator.

## Adding a feature, checklist

1. Create `feature/<capability>` and declare `@Serializable ... : NavKey` routes.
2. Add the Navigation 3 artifacts the module uses (at least `navigation3-runtime`; `navigation3-ui` when it builds its own `NavDisplay`).
3. Implement `WeftNavEntry` with `@Factory(binds = [WeftNavEntry::class])` and register the entries in `install`.
4. Register the `WeftNavController` in the app graph if the app does not have one.
5. Verify: `./gradlew verifyWeftDependencies`, `./gradlew verifyWeftPlugins`, and `python3 scripts/weft.py verify --project <app>`.

`python3 scripts/weft.py verify --project <app>` fails when the presentation module does not collect entries with `getAll<WeftNavEntry>()`, or when a feature module declares `NavKey` routes without a `@Factory` `WeftNavEntry`.
