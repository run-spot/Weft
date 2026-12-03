package run.thespot.weft.game.unity

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Platform surface that hosts the Unity player for [controller].
 *
 * Android creates the `UnityPlayer` view and attaches its reflective bridge; iOS hosts the view the
 * app-supplied `UnityFrameworkBridge` returned; Desktop and Web render the unsupported placeholder.
 */
@Composable
internal expect fun UnityGamePlatformSurface(
    controller: WeftGameController,
    config: UnityGameConfig,
    modifier: Modifier,
)

/**
 * State a controller starts in on this target.
 *
 * Android and iOS begin at [WeftGameState.Initializing] because a player can be created on demand.
 * A target without a Unity runtime starts at [WeftGameState.Unsupported], so a shared screen shows
 * an explanation instead of an empty box.
 */
internal expect fun unityGamePlatformInitialState(): WeftGameState
