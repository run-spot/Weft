package run.thespot.weft.navigation

import androidx.compose.runtime.Composable
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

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

    // The spike's modes: every one names a spec for each of the three moments, and the default one
    // keeps the objects an app ships so a host that does not pass a motion is unchanged.
    @Test
    fun everyMotionNamesASpec() {
        WeftNavMotion.entries.forEach { motion ->
            assertNotNull(WeftNavTransitions.pushSpecFor(motion))
            assertNotNull(WeftNavTransitions.popSpecFor(motion))
            assertNotNull(WeftNavTransitions.predictivePopSpecFor(motion))
        }
    }

    @Test
    fun thePlatformMotionKeepsTheShippedSpecs() {
        assertSame(
            WeftNavTransitions.pushSpec,
            WeftNavTransitions.pushSpecFor(WeftNavMotion.PlatformDefault),
        )
        assertSame(
            WeftNavTransitions.popSpec,
            WeftNavTransitions.popSpecFor(WeftNavMotion.PlatformDefault),
        )
    }

    @Test
    fun theCutMotionRemovesBothSides() {
        assertEquals(EnterTransition.None, WeftNavTransitions.cut.targetContentEnter)
        assertEquals(ExitTransition.None, WeftNavTransitions.cut.initialContentExit)
    }

    @Test
    fun theCrossFadeKeepsBothSidesAnimating() {
        assertNotEquals(EnterTransition.None, WeftNavTransitions.crossFade.targetContentEnter)
        assertNotEquals(ExitTransition.None, WeftNavTransitions.crossFade.initialContentExit)
    }
}

private data class TestScene(override val key: Any) : Scene<NavKey> {
    override val entries: List<NavEntry<NavKey>> = emptyList()
    override val previousEntries: List<NavEntry<NavKey>> = emptyList()
    override val content: @Composable () -> Unit = {}
}
