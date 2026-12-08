package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `WeftNavController.backStack`: the published stack shape follows every mutation and the host. */
class WeftNavBackStackStreamTest {
    private val home: NavKey = TestRoute("home")
    private val detail: NavKey = TestRoute("detail")

    @Test
    fun backStackStartsEmpty() {
        val controller = WeftNavController()

        assertEquals(emptyList(), controller.backStack.value)
        assertFalse(controller.attached.value)
    }

    @Test
    fun attachPublishesACopyOfTheRestoredStack() {
        val controller = WeftNavController()
        val hostStack = mutableListOf(home)

        controller.attach(hostStack)

        assertEquals(listOf(home), controller.backStack.value)

        // The publish is a snapshot: a host edit that never publishes cannot reach readers.
        hostStack.add(detail)
        assertEquals(listOf(home), controller.backStack.value)
        assertEquals(home, controller.currentRoute)
    }

    @Test
    fun pushPopReplaceEmitTheNewStack() {
        val controller = WeftNavController()
        controller.attach(mutableListOf(home))

        controller.push(detail)
        assertEquals(listOf(home, detail), controller.backStack.value)

        assertTrue(controller.pop())
        assertEquals(listOf(home), controller.backStack.value)

        controller.replaceCurrent(detail)
        assertEquals(listOf(detail), controller.backStack.value)

        controller.replaceAll(home)
        assertEquals(listOf(home), controller.backStack.value)
    }

    @Test
    fun detachEmitsEmptyAndClearsCurrentRoute() {
        val controller = WeftNavController()
        val hostStack = mutableListOf(home)
        controller.attach(hostStack)
        controller.push(detail)

        controller.detach(hostStack)

        assertEquals(emptyList(), controller.backStack.value)
        assertNull(controller.currentRoute)
        assertFalse(controller.attached.value)
    }

    @Test
    fun detachOfAnotherHostKeepsTheStream() {
        val controller = WeftNavController()
        val first = mutableListOf(home)
        val second = mutableListOf(detail)
        controller.attach(first)
        controller.attach(second)

        controller.detach(first)

        assertEquals(listOf(detail), controller.backStack.value)
        assertTrue(controller.attached.value)
    }

    @Test
    fun publishBackStackReflectsTheHostBackHandling() {
        val controller = WeftNavController()
        val hostStack = mutableListOf(home, detail)
        controller.attach(hostStack)

        // The host pops for system back itself, outside the controller, then publishes.
        hostStack.removeAt(hostStack.lastIndex)
        controller.publishBackStack(hostStack)

        assertEquals(listOf(home), controller.backStack.value)
        assertEquals(home, controller.currentRoute)
    }

    @Test
    fun publishBackStackKeepsCurrentRouteOnTheRealTop() {
        val controller = WeftNavController()
        controller.attach(mutableListOf(home))

        controller.publishBackStack(listOf(home, detail))
        assertEquals(detail, controller.currentRoute)

        controller.publishBackStack(listOf(home))
        assertEquals(home, controller.currentRoute)
        assertEquals(listOf(home), controller.backStack.value)
    }

    @Test
    fun currentRouteMatchesTheLastEntry() {
        val controller = WeftNavController()
        controller.attach(mutableListOf(home))
        assertEquals(controller.backStack.value.last(), controller.currentRoute)

        controller.push(detail)
        assertEquals(controller.backStack.value.last(), controller.currentRoute)

        controller.pop()
        assertEquals(controller.backStack.value.last(), controller.currentRoute)

        controller.replaceCurrent(TestRoute("settings"))
        assertEquals(controller.backStack.value.last(), controller.currentRoute)

        controller.replaceAll(home)
        assertEquals(controller.backStack.value.last(), controller.currentRoute)
    }
}
