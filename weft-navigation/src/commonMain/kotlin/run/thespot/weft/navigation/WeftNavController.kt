package run.thespot.weft.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey

/**
 * Navigation operations that feature entries can receive through constructor injection.
 *
 * A [WeftNavHost] attaches its saved back stack for the duration of its composition. Operations
 * issued before attachment are ignored, allowing the controller to be created by dependency
 * injection independently of the host lifecycle.
 */
public open class WeftNavController {
    private var attachedBackStack: MutableList<NavKey>? = null

    /** The route at the top of the currently attached back stack, or `null` when detached. */
    public var currentRoute: NavKey? by mutableStateOf(null)
        private set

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

    internal fun attach(backStack: MutableList<NavKey>): Unit {
        attachedBackStack = backStack
        synchronizeCurrentRoute(backStack)
    }

    internal fun detach(backStack: MutableList<NavKey>): Unit {
        if (attachedBackStack !== backStack) return
        attachedBackStack = null
        currentRoute = null
    }

    internal fun synchronizeCurrentRoute(backStack: MutableList<NavKey>): Unit {
        if (attachedBackStack === backStack) {
            currentRoute = backStack.lastOrNull()
        }
    }
}
