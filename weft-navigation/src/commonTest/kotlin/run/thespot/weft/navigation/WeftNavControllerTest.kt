package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `WeftNavController`: entry features manipulate the host back stack through constructor injection. */
class WeftNavControllerTest {
    private val home: NavKey = TestRoute("home")
    private val detail: NavKey = TestRoute("detail")

    @Test
    fun operationsBeforeAttachmentAreIgnored() {
        val controller = WeftNavController()

        controller.push(detail)
        controller.replaceAll(detail)
        controller.replaceCurrent(detail)

        assertFalse(controller.pop())
        assertEquals(0, controller.backStackSize())
        assertNull(controller.currentRoute)
    }

    @Test
    fun pushAndPopKeepTheBackStackAndCurrentRouteInSync() {
        val controller = WeftNavController()
        val backStack = mutableListOf(home)
        controller.attach(backStack)

        assertEquals(home, controller.currentRoute)
        assertEquals(1, controller.backStackSize())

        controller.push(detail)

        assertEquals(listOf(home, detail), backStack)
        assertEquals(detail, controller.currentRoute)
        assertEquals(2, controller.backStackSize())

        assertTrue(controller.pop())

        assertEquals(listOf(home), backStack)
        assertEquals(home, controller.currentRoute)
        assertFalse(controller.pop())
        assertEquals(listOf(home), backStack)
    }

    @Test
    fun replaceCurrentSwapsOnlyTheTopRoute() {
        val controller = WeftNavController()
        val backStack = mutableListOf(home)
        controller.attach(backStack)

        controller.replaceCurrent(detail)

        assertEquals(listOf(detail), backStack)
        assertEquals(detail, controller.currentRoute)

        controller.replaceCurrent(home)

        assertEquals(listOf(home), backStack)
    }

    @Test
    fun replaceAllLeavesOnlyTheNewRoot() {
        val controller = WeftNavController()
        val backStack = mutableListOf(home)
        controller.attach(backStack)
        controller.push(detail)

        controller.replaceAll(TestRoute("settings"))

        assertEquals(1, backStack.size)
        assertEquals(TestRoute("settings"), controller.currentRoute)
    }

    @Test
    fun detachStopsTrackingTheBackStack() {
        val controller = WeftNavController()
        val backStack = mutableListOf(home)
        controller.attach(backStack)

        controller.detach(backStack)
        controller.push(detail)

        assertEquals(listOf(home), backStack)
        assertNull(controller.currentRoute)
    }

    @Test
    fun detachIgnoresAnotherHostBackStack() {
        val controller = WeftNavController()
        val first = mutableListOf(home)
        val second = mutableListOf(detail)
        controller.attach(first)
        controller.attach(second)

        controller.detach(first)
        controller.push(home)

        assertEquals(listOf(detail, home), second)
        assertEquals(home, controller.currentRoute)
    }
}
