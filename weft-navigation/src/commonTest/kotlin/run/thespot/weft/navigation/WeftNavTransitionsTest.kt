package run.thespot.weft.navigation

import androidx.compose.runtime.Composable
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** `WeftNavTransitions`: the push, pop, and predictive-pop specs shared with RunTheSpot. */
class WeftNavTransitionsTest {
    @Test
    fun identicalScenesSkipTheTransition() {
        val scene = TestScene("home")

        listOf(
            WeftNavTransitions.push(scene, scene),
            WeftNavTransitions.pop(scene, scene),
            WeftNavTransitions.predictivePop(scene, scene, 0),
        ).forEach { transform ->
            assertEquals(EnterTransition.None, transform.targetContentEnter)
            assertEquals(ExitTransition.None, transform.initialContentExit)
        }
    }

    @Test
    fun differentScenesAnimateWithTheConfiguredSpecs() {
        val initial = TestScene("home")
        val target = TestScene("detail")

        assertNotNull(WeftNavTransitions.push(initial, target))
        assertNotNull(WeftNavTransitions.pop(initial, target))
        assertNotNull(WeftNavTransitions.predictivePop(initial, target, 0))
    }

    @Test
    fun platformSpecIsAvailableForEveryTarget() {
        assertNotNull(weftPlatformPredictivePopTransitionSpec())
    }

    @Test
    fun transitionOffsetStaysSlight() {
        assertEquals(0.05f, WeftNavTransitions.WIDTH_OFFSET_PERCENT)
    }
}

private data class TestScene(override val key: Any) : Scene<NavKey> {
    override val entries: List<NavEntry<NavKey>> = emptyList()
    override val previousEntries: List<NavEntry<NavKey>> = emptyList()
    override val content: @Composable () -> Unit = {}
}
