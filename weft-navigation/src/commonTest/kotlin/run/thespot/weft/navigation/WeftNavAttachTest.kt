package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `WeftNavController.attached` and `awaitAttached`: attach notifications for host readiness. */
class WeftNavAttachTest {
    private val home: NavKey = TestRoute("home")

    @Test
    fun attachedIsFalseBeforeAttach() {
        assertFalse(WeftNavController().attached.value)
    }

    @Test
    fun attachAndDetachToggleTheFlag() {
        val controller = WeftNavController()
        val hostStack = mutableListOf(home)

        controller.attach(hostStack)
        assertTrue(controller.attached.value)

        controller.detach(hostStack)
        assertFalse(controller.attached.value)
    }

    @Test
    fun awaitAttachedReturnsImmediatelyWhenAttached() = runTest {
        val controller = WeftNavController()
        controller.attach(mutableListOf(home))

        assertTrue(controller.awaitAttached())
    }

    @Test
    fun awaitAttachedReturnsFalseOnTimeout() = runTest {
        val controller = WeftNavController()

        assertFalse(controller.awaitAttached())

        // A late attach after the wait ran out is not an error; the stream simply reports it.
        controller.attach(mutableListOf(home))
        assertTrue(controller.attached.value)
    }
}
