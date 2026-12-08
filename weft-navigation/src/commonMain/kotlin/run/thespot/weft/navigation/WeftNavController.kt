package run.thespot.weft.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Navigation operations that feature entries can receive through constructor injection.
 *
 * A [WeftNavHost] attaches its saved back stack for the duration of its composition. Operations
 * issued before attachment are ignored, allowing the controller to be created by dependency
 * injection independently of the host lifecycle.
 *
 * Two read-only streams describe the attached host: [backStack] publishes the stack shape and
 * [attached] publishes whether any host is attached. [currentRoute] stays Compose state so screen
 * scoped analytics can follow it with `snapshotFlow`.
 *
 * An app may pass [WeftNavInterceptor]s to the constructor. Every request then runs the interceptor
 * chain before the stack changes, so a route that needs a condition the app owns (a signed-in
 * session, an unlocked vault) can be refused or replaced. [lastRefusal] reports what happened to the
 * last request.
 */
public open class WeftNavController {
    private var attachedBackStack: MutableList<NavKey>? = null

    private val mutableBackStack: MutableStateFlow<List<NavKey>> = MutableStateFlow(emptyList())
    private val mutableAttached: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val interceptors: List<WeftNavInterceptor>

    /** No interceptors: every request enters the back stack as it was asked. */
    public constructor() {
        interceptors = emptyList()
    }

    /**
     * @param interceptors checks that run in order before a request enters the back stack; the first
     *   answer that is not [WeftNavInterception.Allow] decides. The list is copied.
     */
    public constructor(interceptors: List<WeftNavInterceptor>) {
        this.interceptors = interceptors.toList()
    }

    /** The route at the top of the currently attached back stack, or `null` when detached. */
    public var currentRoute: NavKey? by mutableStateOf(null)
        private set

    /**
     * The last request an interceptor refused or redirected, or `null` when the last request passed.
     *
     * Every request rewrites it, so a screen that shows a banner reads the outcome of the request it
     * just made. It is cleared when the attached host detaches, because the record is about a stack
     * that no longer exists. `pop()` is not a request and does not touch it.
     */
    public var lastRefusal: WeftNavRefusal? by mutableStateOf(null)
        private set

    /**
     * The attached back stack, bottom first, or an empty list when no host is attached.
     *
     * Emits a new immutable list on attach, detach, and every mutation — including the host's own
     * back handling, which changes the stack without going through this class.
     */
    public val backStack: StateFlow<List<NavKey>> = mutableBackStack.asStateFlow()

    /** `true` while a host's back stack is attached. Emits on attach and detach. */
    public val attached: StateFlow<Boolean> = mutableAttached.asStateFlow()

    /** Pushes [route] as a feature's own navigation. */
    public fun push(route: NavKey): Unit = push(route, WeftNavOrigin.Feature)

    /**
     * Pushes [route] onto the attached back stack when a host is attached and the interceptor chain
     * allows it.
     *
     * @param origin where the request came from, handed to every interceptor.
     */
    public fun push(route: NavKey, origin: WeftNavOrigin): Unit {
        val backStack = attachedBackStack ?: return
        val allowed = resolveRequest(route, origin) ?: return
        backStack.add(allowed)
        synchronizeCurrentRoute(backStack)
    }

    /**
     * Removes the top route when the attached back stack has more than its root route.
     *
     * A back action is not a request: interceptors do not run, and the app that needs a confirmation
     * dialog puts it in `WeftNavHost`'s `onBack`.
     *
     * @return `true` if a route was removed, or `false` when detached or already at the root.
     */
    public fun pop(): Boolean {
        val backStack = attachedBackStack ?: return false
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        synchronizeCurrentRoute(backStack)
        return true
    }

    /** Clears the attached back stack and makes [route] its only entry, when the chain allows it. */
    public fun replaceAll(route: NavKey): Unit = replaceAll(route, WeftNavOrigin.Feature)

    /** Clears the attached back stack and makes [route] its only entry, when the chain allows it. */
    public fun replaceAll(route: NavKey, origin: WeftNavOrigin): Unit {
        val backStack = attachedBackStack ?: return
        val allowed = resolveRequest(route, origin) ?: return
        backStack.clear()
        backStack.add(allowed)
        synchronizeCurrentRoute(backStack)
    }

    /** Replaces the top route, or adds [route] if the attached back stack is empty. */
    public fun replaceCurrent(route: NavKey): Unit = replaceCurrent(route, WeftNavOrigin.Feature)

    /** Replaces the top route, or adds [route] if the attached back stack is empty. */
    public fun replaceCurrent(route: NavKey, origin: WeftNavOrigin): Unit {
        val backStack = attachedBackStack ?: return
        val allowed = resolveRequest(route, origin) ?: return
        if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
        backStack.add(allowed)
        synchronizeCurrentRoute(backStack)
    }

    /** Returns the number of entries in the attached back stack, or zero when detached. */
    public fun backStackSize(): Int = attachedBackStack?.size ?: 0

    /**
     * Publishes [routes] as the attached back stack and makes its last entry [currentRoute].
     *
     * [WeftNavHost] calls this from the composition thread. It is public so a custom host can
     * publish the stack it owns when it changes the stack without going through this class.
     *
     * Pass the host's actual stack, bottom first: [currentRoute] is the value apps read to know
     * what is on screen (screen tracking, deep-link banners, session restore), so a list that is
     * not the host's current stack reports a screen that is not there.
     *
     * @param routes the host's current back stack; the list is copied, not retained.
     */
    public fun publishBackStack(routes: List<NavKey>): Unit {
        val published = routes.toList()
        mutableBackStack.value = published
        currentRoute = published.lastOrNull()
    }

    /**
     * Waits until a host attaches.
     *
     * @param timeoutMillis how long to wait. The default of 5,000 ms stays above the 4,000 ms a
     *   deep-link handler waits before it holds a link, so the handler's own timeout still wins.
     * @return `true` when a host attached within [timeoutMillis], or `false` when the wait ran out.
     *   Operations stay ignored after `false` until a host attaches.
     */
    public suspend fun awaitAttached(timeoutMillis: Long = 5_000L): Boolean =
        withTimeoutOrNull(timeoutMillis) { attached.first { it } } != null

    internal fun attach(backStack: MutableList<NavKey>): Unit {
        attachedBackStack = backStack
        mutableAttached.value = true
        publishBackStack(backStack.toList())
    }

    internal fun detach(backStack: MutableList<NavKey>): Unit {
        if (attachedBackStack !== backStack) return
        attachedBackStack = null
        mutableAttached.value = false
        publishBackStack(emptyList())
        lastRefusal = null
    }

    internal fun synchronizeCurrentRoute(backStack: MutableList<NavKey>): Unit {
        if (attachedBackStack === backStack) {
            publishBackStack(backStack.toList())
        }
    }

    /**
     * Runs the interceptor chain for one request and records the outcome.
     *
     * The chain runs in list order and the first answer that is not [WeftNavInterception.Allow]
     * decides. A redirect's target runs through the same chain, so an interceptor that guards the
     * replacement too still applies; at most [WEFT_NAV_MAX_REDIRECTS] redirects are followed.
     *
     * @return the route to apply — the request itself, or the last redirect target — or `null` when an
     *   interceptor refused it.
     */
    private fun resolveRequest(route: NavKey, origin: WeftNavOrigin): NavKey? {
        var candidate = route
        var candidateOrigin = origin
        var redirects = 0
        while (true) {
            var decision: WeftNavInterception = WeftNavInterception.Allow
            for (interceptor in interceptors) {
                val answer = interceptor.intercept(candidate, candidateOrigin)
                if (answer !is WeftNavInterception.Allow) {
                    decision = answer
                    break
                }
            }
            when (decision) {
                is WeftNavInterception.Allow -> {
                    lastRefusal = if (redirects == 0) {
                        null
                    } else {
                        WeftNavRefusal.Redirected(route, candidate, origin)
                    }
                    return candidate
                }
                is WeftNavInterception.Refuse -> {
                    lastRefusal = WeftNavRefusal.Refused(candidate, decision.reason, candidateOrigin)
                    return null
                }
                is WeftNavInterception.Redirect -> {
                    redirects += 1
                    if (redirects > WEFT_NAV_MAX_REDIRECTS) {
                        lastRefusal = WeftNavRefusal.Refused(
                            candidate,
                            WEFT_NAV_REDIRECT_LOOP,
                            candidateOrigin,
                        )
                        return null
                    }
                    candidate = decision.route
                    candidateOrigin = decision.origin
                }
            }
        }
    }
}

private const val WEFT_NAV_MAX_REDIRECTS: Int = 8

/** The reason `lastRefusal` carries when redirects exceed [WEFT_NAV_MAX_REDIRECTS]. */
private const val WEFT_NAV_REDIRECT_LOOP: String = "interceptor_loop"
