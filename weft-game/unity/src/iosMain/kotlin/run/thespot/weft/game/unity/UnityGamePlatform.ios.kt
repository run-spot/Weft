package run.thespot.weft.game.unity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameException
import run.thespot.weft.core.game.WeftGameState

/**
 * iOS Unity surface.
 *
 * The view to host comes from the app's [UnityFrameworkBridge], which is the only object that can
 * link `UnityFramework`. When the app registered no bridge, the surface explains that instead of
 * rendering an empty box: a shared iOS composition root still runs and the game screen is the only
 * place that reports the missing piece.
 */
@Composable
internal actual fun UnityGamePlatformSurface(
    controller: WeftGameController,
    config: UnityGameConfig,
    modifier: Modifier,
) {
    val framework = UnityFrameworkBridgeRegistry.current()
    if (framework == null) {
        MissingUnityFrameworkSurface(controller = controller, modifier = modifier)
        return
    }

    key(framework) {
        val host = remember(framework, controller, config) {
            IosUnityGameHost(controller = controller, config = config, framework = framework)
        }

        DisposableEffect(host) {
            host.attach()
            onDispose(host::detach)
        }

        UIKitView(
            factory = { host.containerView() },
            modifier = modifier,
            update = { host.update() },
            onRelease = { host.detach() },
        )
    }
}

internal actual fun unityGamePlatformInitialState(
    @Suppress("UNUSED_PARAMETER") config: UnityGameConfig,
): WeftGameState = WeftGameState.Initializing

@Composable
private fun MissingUnityFrameworkSurface(
    controller: WeftGameController,
    modifier: Modifier,
) {
    LaunchedEffect(controller) {
        try {
            controller.transitionTo(
                WeftGameState.Unsupported(
                    "No UnityFrameworkBridge is registered. Call " +
                        "UnityFrameworkBridgeRegistry.shared.install(bridge:) from the iOS app " +
                        "before composing WeftGameView.",
                ),
            )
        } catch (_: WeftGameException) {
            // The surface already closed; nothing to report.
        }
    }
    UnityGameUnsupportedSurface(controller = controller, modifier = modifier)
}
