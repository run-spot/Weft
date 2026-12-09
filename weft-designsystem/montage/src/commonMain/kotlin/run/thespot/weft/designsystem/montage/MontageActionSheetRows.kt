package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import run.thespot.weft.core.designsystem.WeftActionSheetItem

/**
 * The height of one action row, in dp.
 *
 * The system action sheet measures a row at 52 pt on a phone, so the Compose path draws the same and
 * a sheet does not change weight between platforms. `WeftActionSheetMetrics.rowHeight` in
 * `WeftGlassKit` carries the same number for the native path, and its test pins the value.
 */
internal val MontageActionSheetRowHeight = 52.dp

/**
 * The rows of the Compose action sheet: an optional title and message, the actions in order, a
 * divider, and the cancel row last.
 *
 * This is the fallback path — every iOS version presents the system's sheet instead — so it is what
 * Android, Desktop, Web, and a screen that is not in a window yet draw. It is drawn from the same
 * values the native sheet receives, so the two never disagree about which rows exist or which one is
 * destructive.
 */
@Composable
internal fun MontageActionSheetRows(
    title: String?,
    message: String?,
    actions: List<WeftActionSheetItem>,
    cancelLabel: String,
    onDismissRequest: () -> Unit,
) {
    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    if (title != null) {
        BasicText(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            style = typography.title1Bold.copy(color = colors.labelNormal),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (message != null) {
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = message,
            modifier = Modifier.fillMaxWidth(),
            style = typography.body2Regular.copy(color = colors.labelAlternative),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(8.dp))
    actions.forEach { item ->
        MontageActionSheetRow(
            label = item.label,
            enabled = item.enabled,
            color = when {
                !item.enabled -> colors.labelDisable
                item.destructive -> colors.statusNegative
                else -> colors.labelNormal
            },
            textStyle = typography.body1ReadingRegular,
            onClick = item.onClick,
        )
    }
    Spacer(Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.lineNormalNeutral),
    )
    // The cancel row reports the dismissal rather than choosing anything: it is the same outcome as
    // tapping outside the sheet, and a screen closes the sheet from `onDismissRequest`.
    MontageActionSheetRow(
        label = cancelLabel,
        enabled = true,
        color = colors.primaryNormal,
        textStyle = typography.label1Medium,
        onClick = onDismissRequest,
    )
}

@Composable
private fun MontageActionSheetRow(
    label: String,
    enabled: Boolean,
    color: Color,
    textStyle: TextStyle,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(MontageActionSheetRowHeight)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = label,
            style = textStyle.copy(color = color),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
