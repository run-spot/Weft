package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The browser has no glass material for a button, so the caller draws the Compose one.
 */
@Composable
internal actual fun WeftGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
): Boolean = false
