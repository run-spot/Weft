package run.thespot.weft.game.unity

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Desktop JVM surface for a Unity WebGL build.
 *
 * Unity ships no Desktop JVM player, so Desktop runs the Web target of the game: the export's
 * loader, data, framework, and code files are hosted in the operating system's web view (WKWebView,
 * WebView2, or WebKitGTK through `:weft-webview`), or an existing hosted page is adopted. A
 * configuration that names no build reports [WeftGameState.Unsupported] with the property to fill
 * in, so a shared composition root still runs and only the game screen explains what is missing.
 */
@Composable
internal actual fun UnityGamePlatformSurface(
    controller: WeftGameController,
    config: UnityGameConfig,
    modifier: Modifier,
) {
    val web = config.web
    if (!web.isConfigured()) {
        UnityGameUnsupportedSurface(controller = controller, modifier = modifier)
        return
    }
    DesktopUnityWebSurface(controller = controller, web = web, modifier = modifier)
}

internal actual fun unityGamePlatformInitialState(config: UnityGameConfig): WeftGameState {
    val reason = unityWebUnconfiguredReason(platform = "Desktop", web = config.web)
    return if (reason == null) WeftGameState.Initializing else WeftGameState.Unsupported(reason)
}
