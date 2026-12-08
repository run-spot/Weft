package run.thespot.weft.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import run.thespot.weft.navigation.WeftNavController
import run.thespot.weft.navigation.WeftNavOrigin
import run.thespot.weft.navigation.WeftNavRefusal

/**
 * A check that runs before a deep link navigates.
 *
 * A guard is where an app puts the condition it already owns: signed-in state, onboarding, a
 * biometric lock. The module never guesses those, it only asks and obeys three answers.
 *
 * The check is `suspend` because the answer usually lives behind a store or a prompt, and it receives
 * both the route and the link so a guard can decide per target as well as per user.
 */
public fun interface WeftDeepLinkGuard {
    /** Decides whether [route] reached through [link] may open now. */
    public suspend fun check(route: NavKey, link: WeftLink): WeftDeepLinkGuardDecision
}

/** What a [WeftDeepLinkGuard] decided. */
public sealed interface WeftDeepLinkGuardDecision {
    /** The route may open now. */
    public data object Allow : WeftDeepLinkGuardDecision

    /**
     * The route cannot open yet, for example behind a login screen.
     *
     * The link stays pending; the app calls [WeftDeepLinkHandler.resume] once the condition holds and
     * the same link continues, so a user who signs in from a deep link still lands on it.
     */
    public data class Hold(public val reason: String) : WeftDeepLinkGuardDecision

    /** The route must never open, for example a deleted record or a missing permission. */
    public data class Block(public val reason: String) : WeftDeepLinkGuardDecision
}

/** Where the handler is with the links it has received. */
public sealed interface WeftDeepLinkState {
    /** Nothing has arrived. */
    public data object Idle : WeftDeepLinkState

    /** A link is being resolved and checked. */
    public data class Resolving(public val link: WeftLink) : WeftDeepLinkState

    /** A link is waiting: either for the navigation host or for a guard to release it. */
    public data class Pending(
        public val link: WeftLink,
        public val route: NavKey,
        public val cause: WeftDeepLinkPendingCause,
    ) : WeftDeepLinkState

    /** The route is being applied to the back stack. */
    public data class Navigating(public val route: NavKey) : WeftDeepLinkState

    /** The route opened. */
    public data class Handled(public val link: WeftLink, public val route: NavKey) :
        WeftDeepLinkState

    /** The link did not open; [reason] says why and the app stays where it is. */
    public data class Dropped(
        public val link: WeftLink?,
        public val reason: WeftDeepLinkDropReason,
        public val detail: String,
    ) : WeftDeepLinkState
}

/** Why a link is waiting instead of opening. */
public enum class WeftDeepLinkPendingCause {
    /** The navigation host has not attached yet, which is the normal cold-start order. */
    HostNotReady,

    /** A guard answered [WeftDeepLinkGuardDecision.Hold]. */
    GuardHeld,
}

/** Why a link was dropped. */
public enum class WeftDeepLinkDropReason {
    /** No feature answers this link. */
    Unhandled,

    /** The text was not a link. */
    MalformedLink,

    /** A typed parameter did not convert, or the route builder returned `null`. */
    InvalidParameter,

    /** The route builder threw. */
    RouteBuildFailed,

    /** A guard refused the route permanently. */
    Blocked,

    /** The route the link points at is already on top of the stack. */
    AlreadyVisible,
}

/**
 * What the navigation surface did with a route the handler asked it to open.
 *
 * `weft-navigation` runs its interceptors on every request, so "the handler called `push`" and "the
 * link opened" are not the same statement. A refusal opens nothing and is reported as
 * [WeftDeepLinkDropReason.Blocked]; a redirect opens the interceptor's screen, so it counts as
 * handled and the state names the route that actually opened.
 */
internal sealed interface WeftDeepLinkNavOutcome {
    /** The route entered the back stack as asked. */
    data object Applied : WeftDeepLinkNavOutcome

    /** An interceptor put [route] on the stack instead of the requested route. */
    data class Redirected(val route: NavKey) : WeftDeepLinkNavOutcome

    /** An interceptor refused the request; the back stack did not change. */
    data class Refused(val reason: String) : WeftDeepLinkNavOutcome

    /** No host was attached, so the request never reached the interceptors. */
    data object NotApplied : WeftDeepLinkNavOutcome
}

/**
 * The navigation surface a handler drives.
 *
 * `WeftNavController` already *is* this surface; the interface exists so the state machine can be
 * tested without a composition, because `WeftNavController` attaches its back stack through an
 * `internal` call that another module cannot make.
 */
internal interface WeftDeepLinkHost {
    val currentRoute: NavKey?

    /**
     * `true` while a navigation host is attached and accepts operations.
     *
     * This is the readiness signal, not the stack depth: a host may attach an empty stack (a custom
     * host without a root route, or a restore that has not put its root back yet) and still take the
     * route.
     */
    val attached: StateFlow<Boolean>

    /**
     * Waits until a host attaches.
     *
     * @return `true` when attached within [timeoutMillis], `false` when the wait ran out.
     */
    suspend fun awaitAttached(timeoutMillis: Long): Boolean

    /**
     * Pushes [route] and reports what the navigation surface did with it.
     *
     * @param origin where the request came from, handed to every interceptor.
     */
    fun push(route: NavKey, origin: WeftNavOrigin): WeftDeepLinkNavOutcome

    /** Clears the stack and pushes [route], reporting the outcome like [push]. */
    fun replaceAll(route: NavKey, origin: WeftNavOrigin): WeftDeepLinkNavOutcome
}

/** The adapter from [WeftNavController] onto [WeftDeepLinkHost]. */
internal class WeftNavControllerHost(
    private val controller: WeftNavController,
) : WeftDeepLinkHost {
    override val currentRoute: NavKey? get() = controller.currentRoute

    override val attached: StateFlow<Boolean> get() = controller.attached

    override suspend fun awaitAttached(timeoutMillis: Long): Boolean =
        controller.awaitAttached(timeoutMillis)

    override fun push(route: NavKey, origin: WeftNavOrigin): WeftDeepLinkNavOutcome {
        if (!controller.attached.value) return WeftDeepLinkNavOutcome.NotApplied
        controller.push(route, origin)
        return controller.outcome()
    }

    override fun replaceAll(route: NavKey, origin: WeftNavOrigin): WeftDeepLinkNavOutcome {
        if (!controller.attached.value) return WeftDeepLinkNavOutcome.NotApplied
        controller.replaceAll(route, origin)
        return controller.outcome()
    }

    /**
     * Reads the record the controller kept for the request that just ran.
     *
     * `WeftNavController` rewrites `lastRefusal` on every request, so at this point it describes this
     * call and nothing earlier: `null` means the route was applied, `Redirected` names the screen the
     * interceptor chose, `Refused` means the stack did not move. The attach check above is what keeps
     * the record from being a stale one — an ignored request leaves the previous record in place.
     */
    private fun WeftNavController.outcome(): WeftDeepLinkNavOutcome =
        when (val refusal = lastRefusal) {
            null -> WeftDeepLinkNavOutcome.Applied
            is WeftNavRefusal.Redirected -> WeftDeepLinkNavOutcome.Redirected(refusal.to)
            is WeftNavRefusal.Refused -> WeftDeepLinkNavOutcome.Refused(refusal.reason)
        }
}

/**
 * Takes the links the operating system, a push notification, or a browser hands the app and turns
 * them into navigation.
 *
 * Two orderings make this a state machine rather than a call. The first is the platform's: an
 * activity's `onNewIntent`, an `onOpenURL`, and a push listener are callbacks on the UI thread, and
 * `WeftNavController` ignores operations issued before its host attaches. So a link that arrives
 * before the host is `Pending(HostNotReady)`, and a pump waits on the controller's `attached` signal
 * ([WeftNavController.awaitAttached]) and applies the link as soon as a host attaches. The wait is
 * bounded by `hostReadyTimeoutMillis`; a link that outlives it is kept, not dropped. The second is
 * the app's: a guard may answer [WeftDeepLinkGuardDecision.Hold], and [resume] continues the same
 * link once the app clears the condition.
 *
 * A link with no guards is resolved and applied on the caller's thread, so the state a screen reads
 * right after `handle(...)` is already final. A link with guards continues in [scope], because a
 * guard may suspend.
 *
 * The last link wins. A cold start can deliver a deep link and a push notification moments apart, and
 * the later one is the user's actual intent.
 *
 * The navigation controller runs the app's interceptors on every request, so the last step is theirs:
 * an interceptor's redirect is reported as [WeftDeepLinkState.Handled] on the screen it chose (a
 * screen did open), and its refusal as [WeftDeepLinkState.Dropped] with
 * [WeftDeepLinkDropReason.Blocked] and the interceptor's reason in the detail.
 *
 * @param resolver turns link text into a route.
 * @param controller the app's navigation controller.
 * @param guards checks that run in order before navigating; the first answer that is not
 *   [WeftDeepLinkGuardDecision.Allow] decides.
 * @param config the app's link policy, shared with the resolver.
 * @param scope the scope a guard's answer resumes in; an app that creates the handler before its main
 *   dispatcher exists passes its own.
 */
public class WeftDeepLinkHandler internal constructor(
    private val resolver: WeftDeepLinkResolver,
    private val host: WeftDeepLinkHost,
    private val guards: List<WeftDeepLinkGuard>,
    private val config: WeftDeepLinkConfig,
    private val scope: CoroutineScope,
) {
    public constructor(
        resolver: WeftDeepLinkResolver,
        controller: WeftNavController,
        guards: List<WeftDeepLinkGuard> = emptyList(),
        config: WeftDeepLinkConfig = WeftDeepLinkConfig(),
        scope: CoroutineScope = CoroutineScope(
            SupervisorJob() + weftDeepLinkDefaultDispatcher(),
        ),
    ) : this(resolver, WeftNavControllerHost(controller), guards, config, scope)

    private val mutableState: MutableStateFlow<WeftDeepLinkState> =
        MutableStateFlow(WeftDeepLinkState.Idle)

    /** The link the handler is working on, or the last one it finished with. */
    public val state: StateFlow<WeftDeepLinkState> = mutableState

    private var generation: Long = 0
    private var pumpJob: Job? = null
    private var lastLaunchMode: WeftDeepLinkMode = WeftDeepLinkMode.Push

    /** Handles link text from a platform entry point. */
    public fun handle(raw: String) {
        submit { resolver.resolve(raw) }
    }

    /** Handles an already parsed link. */
    public fun handle(link: WeftLink) {
        submit { resolver.resolve(link) }
    }

    /** Handles the route a push notification carries. */
    public fun handlePush(route: String, data: Map<String, String> = emptyMap()) {
        submit { resolver.resolvePushRoute(route, data) }
    }

    /**
     * Releases a pending link after the app satisfied the condition a guard held it for.
     *
     * Calling it with nothing pending does nothing, so a screen can call it from a lifecycle edge
     * without tracking the handler's state.
     */
    public fun resume() {
        val pending = mutableState.value as? WeftDeepLinkState.Pending ?: return
        val current = ++generation
        val link = pending.link
        val route = pending.route
        val mode = lastLaunchMode
        if (guards.isEmpty()) {
            navigate(current, link, route, mode)
        } else {
            scope.launch { consultGuards(current, link, route, mode) }
        }
    }

    /** Throws away a pending link, for example when the user dismisses the app's banner. */
    public fun discardPending() {
        if (mutableState.value is WeftDeepLinkState.Pending) {
            generation += 1
            mutableState.value = WeftDeepLinkState.Idle
        }
    }

    /**
     * Starts watching the navigation host.
     *
     * Call it once from the composition that owns the host; [rememberWeftDeepLinkHandler] does it.
     * Calling it again replaces the previous watch.
     */
    public fun attach(scope: CoroutineScope) {
        detach()
        pumpJob = scope.launch {
            while (isActive) {
                val pending = mutableState.first {
                    it is WeftDeepLinkState.Pending &&
                        it.cause == WeftDeepLinkPendingCause.HostNotReady
                } as WeftDeepLinkState.Pending
                val ready = host.attached.value ||
                    host.awaitAttached(config.hostReadyTimeoutMillis)
                if (!ready) {
                    // The host never attached inside the timeout. The link is kept, not dropped:
                    // the next link, resume(), or a later attach() call can still take it.
                    mutableState.first { it !== pending }
                    continue
                }
                // A newer link may have replaced this one while the wait ran, and the replaced link
                // must never be the route that opens.
                if (mutableState.value !== pending) continue
                navigate(generation, pending.link, pending.route, lastLaunchMode)
            }
        }
    }

    /** Stops watching the navigation host. A pending link survives a detach. */
    public fun detach() {
        pumpJob?.cancel()
        pumpJob = null
    }

    private fun submit(resolve: () -> WeftDeepLinkResolution) {
        val current = ++generation
        when (val resolution = resolve()) {
            is WeftDeepLinkResolution.Rejected -> {
                if (current == generation) {
                    mutableState.value = WeftDeepLinkState.Dropped(
                        link = resolution.link,
                        reason = resolution.failure.toDropReason(),
                        detail = resolution.detail,
                    )
                }
            }
            is WeftDeepLinkResolution.Unhandled -> {
                if (current == generation) {
                    mutableState.value = WeftDeepLinkState.Dropped(
                        link = resolution.link,
                        reason = WeftDeepLinkDropReason.Unhandled,
                        detail = resolution.miss.name,
                    )
                }
            }
            is WeftDeepLinkResolution.Resolved -> {
                if (current != generation) return
                mutableState.value = WeftDeepLinkState.Resolving(resolution.link)
                lastLaunchMode = resolution.deepLink.mode
                val mode = resolution.deepLink.mode
                if (guards.isEmpty()) {
                    navigate(current, resolution.link, resolution.route, mode)
                } else {
                    scope.launch {
                        consultGuards(current, resolution.link, resolution.route, mode)
                    }
                }
            }
        }
    }

    /** Runs every guard in order and continues with the first answer that is not `Allow`. */
    private suspend fun consultGuards(
        current: Long,
        link: WeftLink,
        route: NavKey,
        mode: WeftDeepLinkMode,
    ) {
        var decision: WeftDeepLinkGuardDecision = WeftDeepLinkGuardDecision.Allow
        for (guard in guards) {
            val answer = guard.check(route, link)
            if (current != generation) return
            if (answer !is WeftDeepLinkGuardDecision.Allow) {
                decision = answer
                break
            }
        }
        when (decision) {
            is WeftDeepLinkGuardDecision.Allow -> navigate(current, link, route, mode)
            is WeftDeepLinkGuardDecision.Hold -> {
                if (current == generation) {
                    mutableState.value = WeftDeepLinkState.Pending(
                        link = link,
                        route = route,
                        cause = WeftDeepLinkPendingCause.GuardHeld,
                    )
                }
            }
            is WeftDeepLinkGuardDecision.Block -> {
                if (current == generation) {
                    mutableState.value = WeftDeepLinkState.Dropped(
                        link = link,
                        reason = WeftDeepLinkDropReason.Blocked,
                        detail = decision.reason,
                    )
                }
            }
        }
    }

    /** Applies a route the handler is allowed to open. */
    private fun navigate(
        current: Long,
        link: WeftLink,
        route: NavKey,
        mode: WeftDeepLinkMode,
    ) {
        if (current != generation) return
        if (!host.attached.value) {
            mutableState.value = WeftDeepLinkState.Pending(
                link = link,
                route = route,
                cause = WeftDeepLinkPendingCause.HostNotReady,
            )
            return
        }
        if (host.currentRoute == route) {
            mutableState.value = WeftDeepLinkState.Dropped(
                link = link,
                reason = WeftDeepLinkDropReason.AlreadyVisible,
                detail = "the route is already on top of the back stack",
            )
            return
        }
        mutableState.value = WeftDeepLinkState.Navigating(route)
        val outcome = when (mode) {
            WeftDeepLinkMode.Push -> host.push(route, WeftNavOrigin.DeepLink)
            WeftDeepLinkMode.ReplaceRoot -> host.replaceAll(route, WeftNavOrigin.DeepLink)
        }
        mutableState.value = when (outcome) {
            WeftDeepLinkNavOutcome.Applied -> WeftDeepLinkState.Handled(link, route)
            is WeftDeepLinkNavOutcome.Redirected -> WeftDeepLinkState.Handled(link, outcome.route)
            is WeftDeepLinkNavOutcome.Refused -> WeftDeepLinkState.Dropped(
                link = link,
                reason = WeftDeepLinkDropReason.Blocked,
                detail = "an interceptor refused the route: ${outcome.reason}",
            )
            WeftDeepLinkNavOutcome.NotApplied -> WeftDeepLinkState.Pending(
                link = link,
                route = route,
                cause = WeftDeepLinkPendingCause.HostNotReady,
            )
        }
    }
}

/**
 * Keeps [handler] attached for the life of the composition that calls it.
 *
 * Put it in the composable that owns the navigation host, once:
 *
 * ```kotlin
 * rememberWeftDeepLinkHandler(handler)
 * ```
 */
@Composable
public fun rememberWeftDeepLinkHandler(handler: WeftDeepLinkHandler): WeftDeepLinkHandler {
    val scope = rememberCoroutineScope()
    DisposableEffect(handler) {
        handler.attach(scope)
        onDispose { handler.detach() }
    }
    return handler
}

/** The dispatcher a handler uses when the app does not supply a scope. */
internal expect fun weftDeepLinkDefaultDispatcher(): CoroutineDispatcher

private fun WeftDeepLinkFailure.toDropReason(): WeftDeepLinkDropReason = when (this) {
    WeftDeepLinkFailure.MalformedLink -> WeftDeepLinkDropReason.MalformedLink
    WeftDeepLinkFailure.InvalidParameter -> WeftDeepLinkDropReason.InvalidParameter
    WeftDeepLinkFailure.RouteBuildFailed -> WeftDeepLinkDropReason.RouteBuildFailed
    WeftDeepLinkFailure.Blocked -> WeftDeepLinkDropReason.Blocked
}
