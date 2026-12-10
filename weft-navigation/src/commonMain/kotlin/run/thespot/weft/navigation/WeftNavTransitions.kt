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

    /**
     * A cross-fade with no slide and no scale.
     *
     * The spike's [WeftNavMotion.FadeOnly] motion: a bar Compose cannot transform only has to fade
     * with its scene, so if the bar is the problem this is the cheapest motion that still animates.
     */
    public val crossFade: ContentTransform = fadeIn(tween()) togetherWith fadeOut(tween())

    /** No motion at all: the incoming scene is in place on its first frame. */
    public val cut: ContentTransform = EnterTransition.None togetherWith ExitTransition.None

    /** Transition specification used for a push, in [WeftNavMotion.PlatformDefault]. */
    public val pushSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
        push(initialState, targetState)
    }

    /** Transition specification used for a pop, in [WeftNavMotion.PlatformDefault]. */
    public val popSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
        pop(initialState, targetState)
    }

    /** Transition specification used for a predictive pop, in [WeftNavMotion.PlatformDefault]. */
    public val predictivePopSpec: WeftPredictivePopTransitionSpec = { swipeEdge ->
        predictivePop(initialState, targetState, swipeEdge)
    }

    /** Cross-fade specification: the scene's own values never slide or scale. */
    public val crossFadeSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
        if (initialState == targetState) cut else crossFade
    }

    /** Cut specification: neither side animates, so the two scenes never share a frame. */
    public val cutSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
        cut
    }

    /** Returns the push specification for [motion]. */
    public fun pushSpecFor(
        motion: WeftNavMotion,
    ): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = when (motion) {
        WeftNavMotion.PlatformDefault -> pushSpec
        WeftNavMotion.FadeOnly -> crossFadeSpec
        WeftNavMotion.Immediate -> cutSpec
    }

    /** Returns the pop specification for [motion]. */
    public fun popSpecFor(
        motion: WeftNavMotion,
    ): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = when (motion) {
        WeftNavMotion.PlatformDefault -> popSpec
        WeftNavMotion.FadeOnly -> crossFadeSpec
        WeftNavMotion.Immediate -> cutSpec
    }

    /**
     * Returns the predictive-pop specification for [motion].
     *
     * Only [WeftNavMotion.PlatformDefault] asks the platform: on Apple platforms that is Navigation
     * 3's predictive pop, whose `scaleOut(0.7)` is the motion the spike is measuring. [WeftNavMotion.FadeOnly]
     * is the recorded alternative (D39): the same gesture, cross-faded instead.
     */
    public fun predictivePopSpecFor(motion: WeftNavMotion): WeftPredictivePopTransitionSpec =
        when (motion) {
            WeftNavMotion.PlatformDefault -> weftPlatformPredictivePopTransitionSpec()
            WeftNavMotion.FadeOnly -> { _ -> crossFadeSpec() }
            WeftNavMotion.Immediate -> { _ -> cutSpec() }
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
