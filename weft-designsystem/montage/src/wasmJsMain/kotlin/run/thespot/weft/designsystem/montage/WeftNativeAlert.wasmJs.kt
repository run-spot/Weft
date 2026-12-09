package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertTextField

/**
 * This platform has no native alert, so the caller draws the Compose alert.
 */
@Composable
internal actual fun WeftNativeAlert(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    textFields: List<WeftAlertTextField>,
    actions: List<WeftAlertAction>,
): Boolean = false
