package run.thespot.weft.designsystem.miuix

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertActionKind
import run.thespot.weft.core.designsystem.WeftAlertTextField
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The height of one action capsule, in dp: the same 48 dp the system alert measures.
 */
internal val MiuixAlertActionHeight = 48.dp

/**
 * The Compose alert of the Miuix leaf: the leaf's own `OverlayDialog` surface with the alert's data in
 * it, the way the slot-based [dialog] draws its title and summary.
 *
 * An alert always has a heading or a message, so when the caller gave no title the message takes the
 * dialog's title slot and the summary is left empty — the leaf draws a title line and would otherwise
 * show an empty one.
 *
 * The actions sit in a row of two when there are two or fewer, and in a single column from three up,
 * which is the layout the system alert uses. The keyboard inset is applied to the card, so a field is
 * never covered by the keyboard.
 */
@Composable
internal fun MiuixAlertBody(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    textFields: List<WeftAlertTextField>,
    actions: List<WeftAlertAction>,
    modifier: Modifier,
) {
    OverlayDialog(
        show = visible,
        modifier = modifier,
        title = title ?: message.orEmpty(),
        summary = if (title == null) null else message,
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .imePadding(),
        ) {
            textFields.forEach { field ->
                MiuixTextField(
                    value = field.value,
                    onValueChange = field.onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = field.placeholder,
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    visualTransformation = if (field.secure) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(20.dp))
            MiuixAlertActions(actions)
        }
    }
}

@Composable
private fun MiuixAlertActions(actions: List<WeftAlertAction>) {
    if (actions.size <= 2) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { action ->
                MiuixAlertActionCapsule(action, Modifier.weight(1f))
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions.forEach { action ->
                MiuixAlertActionCapsule(action, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun MiuixAlertActionCapsule(action: WeftAlertAction, modifier: Modifier) {
    val scheme = MiuixTheme.colorScheme
    val labelColor = when {
        !action.enabled -> scheme.disabledOnSurface
        action.kind == WeftAlertActionKind.Cancel -> scheme.primary
        action.kind == WeftAlertActionKind.Destructive -> scheme.error
        else -> scheme.onSurfaceVariantActions
    }
    val fillColor = when {
        action.preferred && action.enabled -> scheme.primary
        else -> Color.Transparent
    }
    val emphasised = action.preferred || action.kind == WeftAlertActionKind.Cancel
    Box(
        modifier = modifier
            .height(MiuixAlertActionHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(fillColor)
            .clickable(
                enabled = action.enabled,
                role = Role.Button,
                onClick = action.onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        MiuixText(
            text = action.label,
            modifier = Modifier.padding(horizontal = 8.dp),
            color = if (action.preferred && action.enabled) Color.White else labelColor,
            fontWeight = if (emphasised) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
