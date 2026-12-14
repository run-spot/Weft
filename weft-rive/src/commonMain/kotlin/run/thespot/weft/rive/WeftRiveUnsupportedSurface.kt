package run.thespot.weft.rive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val UnsupportedBackground = Color(0xFF111827)
private val UnsupportedBorder = Color(0xFF374151)
private val UnsupportedText = Color(0xFFE5E7EB)

/**
 * Placeholder a target without a Rive runtime renders in place of the artboard.
 *
 * It reads the controller state instead of guessing: the box shows the [WeftRiveState.Unsupported]
 * reason the platform reported, the [WeftRiveState.Error] message a runtime reported, or a neutral
 * line while a state is still arriving. The colors are
 * local on purpose - a surface that only exists where a runtime is missing must not depend on a
 * design system being installed, the same reason the Bevy placeholder carries its own palette.
 */
@Composable
internal fun WeftRiveUnsupportedSurface(
    controller: WeftRiveController,
    modifier: Modifier,
) {
    val state by controller.state.collectAsState()
    val reason = when (val current = state) {
        is WeftRiveState.Unsupported -> current.reason
        is WeftRiveState.Error -> current.message
        else -> "Rive is not running on this surface."
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(UnsupportedBackground)
            .border(1.dp, UnsupportedBorder)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = "Rive is not available on this platform.\n$reason",
            style = TextStyle(
                color = UnsupportedText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            ),
        )
    }
}
