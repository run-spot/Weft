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
 */
public open class WeftNavController {
    private var attachedBackStack: MutableList<NavKey>? = null

    private val mutableBackStack: MutableStateFlow<List<NavKey>> = MutableStateFlow(emptyList())
    private val mutableAttached: MutableStateFlow<Boolean> = MutableStateFlow(false)

    /** The route at the top of the currently attached back stack, or `null` when detached. */
    public var currentRoute: NavKey? by mutableStateOf(null)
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

    /** Pushes [route] onto the attached back stack when a host is attached. */
    public fun push(route: NavKey): Unit {
        val backStack = attachedBackStack ?: return
        backStack.add(route)
        synchronizeCurrentRoute(backStack)
    }

    /**
     * Removes the top route when the attached back stack has more than its root route.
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

    /** Clears the attached back stack and makes [route] its only entry. */
    public fun replaceAll(route: NavKey): Unit {
        val backStack = attachedBackStack ?: return
        backStack.clear()
        backStack.add(route)
        synchronizeCurrentRoute(backStack)
    }

    /** Replaces the top route, or adds [route] if the attached back stack is empty. */
    public fun replaceCurrent(route: NavKey): Unit {
        val backStack = attachedBackStack ?: return
        if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
        backStack.add(route)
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
    }

    internal fun synchronizeCurrentRoute(backStack: MutableList<NavKey>): Unit {
        if (attachedBackStack === backStack) {
            publishBackStack(backStack.toList())
        }
    }
}
