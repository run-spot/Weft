package run.thespot.weft.game.bevy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

private val UnsupportedBackground = Color(0xFF111827)
private val UnsupportedBorder = Color(0xFF374151)
private val UnsupportedText = Color(0xFFE5E7EB)

/**
 * Placeholder a target without a Bevy runtime renders in place of the game surface.
 *
 * It reads the controller state instead of guessing: the box shows the [WeftGameState.Unsupported]
 * reason the platform reported, or a neutral line while a state is still arriving. Overlay content
 * stays the caller's: `WeftGameView` composes the HUD above this box.
 */
@Composable
internal fun BevyGameUnsupportedSurface(
    controller: WeftGameController,
    modifier: Modifier,
) {
    val state by controller.state.collectAsState()
    val reason = (state as? WeftGameState.Unsupported)?.reason
        ?: "Bevy is not running on this surface."

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(UnsupportedBackground)
            .border(1.dp, UnsupportedBorder),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = "Bevy is not available on this platform.\n$reason",
            style = TextStyle(color = UnsupportedText),
        )
    }
}
