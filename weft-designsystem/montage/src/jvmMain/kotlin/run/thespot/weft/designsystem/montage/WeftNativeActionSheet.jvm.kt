package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import run.thespot.weft.core.designsystem.WeftActionSheetItem

/**
 * This platform has no native action sheet, so the caller draws the Compose sheet.
 */
@Composable
internal actual fun WeftNativeActionSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    actions: List<WeftActionSheetItem>,
    cancelLabel: String,
    anchor: Rect?,
): Boolean = false
