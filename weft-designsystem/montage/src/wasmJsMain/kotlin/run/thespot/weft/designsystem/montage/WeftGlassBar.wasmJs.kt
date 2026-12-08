package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.designsystem.WeftNavItem

@Composable
internal actual fun WeftGlassBottomBar(
    items: List<WeftNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean = false
