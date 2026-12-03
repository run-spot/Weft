package run.thespot.weft.core.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp

/**
 * Design-time placeholder for [WeftGameView].
 *
 * A real game surface needs an engine player, which a preview cannot start, so this preview
 * installs [PreviewGameEngine]: the same composition, controller, and overlay an app builds, drawn
 * over a solid surface. It covers both [rememberWeftGameController] and [WeftGameView], which keeps
 * the layout, the HUD slot, and the overlay stacking reviewable without a device.
 */
@Preview
@Composable
private fun WeftGameViewPreview() {
    // WEFT_ALLOW_MANUAL_WEFT_INSTALL: a preview installs a placeholder engine because no app runtime exists here.
    val weft = remember { Weft { install(PreviewGamePlugin) } }
    WeftApp(weft) {
        val controller = rememberWeftGameController()
        WeftGameView(controller) {
            BasicText(
                text = "HUD overlay",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                style = androidx.compose.ui.text.TextStyle(color = Color.White),
            )
        }
    }
}

/** Placeholder engine a preview installs; it renders a static surface and never loads a player. */
private object PreviewGamePlugin : WeftGamePlugin<Unit>() {
    override val pluginName: String = "PreviewGame"

    override fun prepare(block: Unit.() -> Unit): WeftGameEngine = PreviewGameEngine
}

private object PreviewGameEngine : WeftGameEngine {
    override val id: String = "preview"

    override val displayName: String = "Preview"

    override val renderer: WeftGameRenderer = { _, modifier ->
        Box(modifier.background(Color(0xFF111827)))
    }

    override fun createController(): WeftGameController =
        WeftGameController(WeftGameState.Running)
}
