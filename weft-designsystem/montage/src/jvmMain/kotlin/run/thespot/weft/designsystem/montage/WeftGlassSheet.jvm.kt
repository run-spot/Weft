package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * This platform has no native sheet material, so the caller keeps its Compose sheet.
 */
@Composable
internal actual fun WeftGlassSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
): Boolean = false
