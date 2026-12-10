package run.thespot.weft.navigation

import androidx.compose.animation.EnterExitState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import run.thespot.weft.core.designsystem.LocalWeftBarLeavingScene

/**
 * Tells each entry whether the scene it belongs to is on its way out.
 *
 * A host composes two scenes while one replaces the other, and each screen draws its own bar, so for
 * the length of a transition there are two bars at the same coordinates — fine on every leaf whose
 * bar is Compose, because the bar moves with its scene, and not fine for a leaf whose bar is a
 * platform view above the Compose canvas, because that view only follows its scene's frame.
 *
 * `AnimatedContent` already keeps each scene it composes in its own enter/exit state: the scene on its
 * way out targets [EnterExitState.PostExit] while the incoming one targets
 * [EnterExitState.Visible]. A decorator runs inside the scene's own content, so it is the one place an
 * entry can learn which of the two it is.
 *
 * Add the decorator to a host together with [WeftNavMotion.FadeOnly] or [WeftNavMotion.Immediate] and
 * a glass bar fades itself out before the incoming one arrives; leave it out and the bar stays where
 * it is, which is the behaviour the spike measures first.
 */
public fun weftBarSceneExitDecorator(): NavEntryDecorator<NavKey> =
    NavEntryDecorator { entry ->
        val leaving =
            LocalNavAnimatedContentScope.current.transition.targetState == EnterExitState.PostExit
        CompositionLocalProvider(LocalWeftBarLeavingScene provides leaving) {
            entry.Content()
        }
    }
