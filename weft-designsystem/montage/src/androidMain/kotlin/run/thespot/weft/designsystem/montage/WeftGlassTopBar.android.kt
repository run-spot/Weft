package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.designsystem.WeftTopBarItem

/**
 * This platform has no native top-bar material, so the caller keeps its Compose row.
 */
@Composable
internal actual fun WeftGlassTopBar(
    title: String,
    leading: WeftTopBarItem?,
    actions: List<WeftTopBarItem>,
    subtitle: String?,
    modifier: Modifier,
): Boolean = false
