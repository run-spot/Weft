package run.thespot.weft.game.unity

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Platform surface that hosts the Unity player for [controller].
 *
 * Android creates the `UnityPlayer` view and attaches its reflective bridge; iOS hosts the view the
 * app-supplied `UnityFrameworkBridge` returned; Web mounts a Unity WebGL build on a DOM canvas; and
 * Desktop hosts the same WebGL build in the operating system's web view. A Desktop or Web surface
 * whose [UnityGameConfig.web] names no build draws the unsupported placeholder instead.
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
 * Desktop and Web begin there too once [UnityGameConfig.web] names a build, because the surface
 * boots it; without a build they start at [WeftGameState.Unsupported], so a shared screen shows an
 * explanation instead of an empty box.
 */
internal expect fun unityGamePlatformInitialState(config: UnityGameConfig): WeftGameState

/**
 * Reason a Desktop or Web surface cannot boot a WebGL build from [web].
 *
 * The text names the platform and the first missing property, so a developer reading the placeholder
 * or a crash report knows which line of the app's composition root to fill in. It returns `null`
 * when the configuration is complete.
 */
internal fun unityWebUnconfiguredReason(platform: String, web: UnityWebConfig): String? {
    if (web.hasHostingPage) return null
    val missing = web.missingBuildSetting() ?: return null
    return "Unity needs a WebGL build on $platform: set UnityGameConfig.web.$missing to the files a " +
        "Unity WebGL export produces (loaderUrl, dataUrl, frameworkUrl, and codeUrl), or set " +
        "web.hostingUrl to a page that already hosts the build."
}
