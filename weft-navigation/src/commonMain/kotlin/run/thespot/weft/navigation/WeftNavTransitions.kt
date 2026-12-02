package run.thespot.weft.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent

/** Standard Weft screen transitions for Navigation 3. */
public object WeftNavTransitions {
    /** Horizontal slide distance as a fraction of the screen width. */
    public const val WIDTH_OFFSET_PERCENT: Float = 0.05f

    /** Enter transition used when a route is pushed. */
    public val pushEnter: EnterTransition = slideInHorizontally(tween(), slightlyRight) + fadeIn()

    /** Exit transition used when a route is pushed. */
    public val pushExit: ExitTransition = slideOutHorizontally(tween(), slightlyLeft) + fadeOut()

    /** Enter transition used when a route is popped. */
    public val popEnter: EnterTransition = slideInHorizontally(tween(), slightlyLeft) + fadeIn()

    /** Exit transition used when a route is popped. */
    public val popExit: ExitTransition = slideOutHorizontally(tween(), slightlyRight) + fadeOut()

    /** Returns the push transition, or no transition when both scenes are equal. */
    public fun push(initialState: Scene<NavKey>, targetState: Scene<NavKey>): ContentTransform =
        if (initialState == targetState) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            pushEnter togetherWith pushExit
        }

    /** Returns the pop transition, or no transition when both scenes are equal. */
    public fun pop(initialState: Scene<NavKey>, targetState: Scene<NavKey>): ContentTransform =
        if (initialState == targetState) {
            EnterTransition.None togetherWith ExitTransition.None
        } else {
            popEnter togetherWith popExit
        }

    /** Returns the predictive-pop transition; the common transition follows the standard pop. */
    @Suppress("UNUSED_PARAMETER")
    public fun predictivePop(
        initialState: Scene<NavKey>,
        targetState: Scene<NavKey>,
        @NavigationEvent.SwipeEdge swipeEdge: Int,
    ): ContentTransform = if (initialState == targetState) {
        EnterTransition.None togetherWith ExitTransition.None
    } else {
        popEnter togetherWith popExit
    }

    /** Transition specification used for a pushed route. */
    public val pushSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
        push(initialState, targetState)
    }

    /** Transition specification used for a popped route. */
    public val popSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
        pop(initialState, targetState)
    }

    /** Transition specification used for a predictive pop gesture. */
    public val predictivePopSpec: WeftPredictivePopTransitionSpec = { swipeEdge ->
        predictivePop(initialState, targetState, swipeEdge)
    }
}

/** Predictive-pop transition callback accepted by Navigation 3's `NavDisplay`. */
public typealias WeftPredictivePopTransitionSpec =
    AnimatedContentTransitionScope<Scene<NavKey>>.(@NavigationEvent.SwipeEdge Int) -> ContentTransform

/** Returns the default predictive-pop transition implementation for the current platform. */
public expect fun weftPlatformPredictivePopTransitionSpec(): WeftPredictivePopTransitionSpec

private val slightlyRight: (Int) -> Int = { width ->
    (width * WeftNavTransitions.WIDTH_OFFSET_PERCENT).toInt()
}

private val slightlyLeft: (Int) -> Int = { width ->
    -1 * (width * WeftNavTransitions.WIDTH_OFFSET_PERCENT).toInt()
}
