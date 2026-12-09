package run.thespot.weft.designsystem.material3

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
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

/**
 * The height of one action capsule, in dp: the same 48 dp the system alert measures.
 */
internal val Material3AlertActionHeight = 48.dp

/**
 * The Compose alert of the Material 3 leaf: `BasicAlertDialog`, because three actions and text fields
 * do not fit the two-button slots of `AlertDialog`.
 *
 * The actions sit in a row of two when there are two or fewer, and in a single column from three up,
 * which is the layout the system alert uses. The keyboard inset is applied to the card, so a field is
 * never covered by the keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Material3AlertBody(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    textFields: List<WeftAlertTextField>,
    actions: List<WeftAlertAction>,
    modifier: Modifier,
) {
    if (!visible) return
    BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .imePadding(),
            ) {
                if (title != null) {
                    Text(text = title, style = MaterialTheme.typography.headlineSmall)
                }
                if (message != null) {
                    if (title != null) Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (textFields.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    textFields.forEach { field ->
                        OutlinedTextField(
                            value = field.value,
                            onValueChange = field.onValueChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = if (field.placeholder.isEmpty()) {
                                null
                            } else {
                                { Text(text = field.placeholder) }
                            },
                            visualTransformation = if (field.secure) {
                                PasswordVisualTransformation()
                            } else {
                                VisualTransformation.None
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Material3AlertActions(actions)
            }
        }
    }
}

@Composable
private fun Material3AlertActions(actions: List<WeftAlertAction>) {
    if (actions.size <= 2) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { action ->
                Material3AlertActionCapsule(action, Modifier.weight(1f))
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions.forEach { action ->
                Material3AlertActionCapsule(action, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Material3AlertActionCapsule(action: WeftAlertAction, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val labelColor = when {
        !action.enabled -> scheme.onSurface.copy(alpha = 0.38f)
        action.preferred -> scheme.onPrimary
        action.kind == WeftAlertActionKind.Cancel -> scheme.primary
        action.kind == WeftAlertActionKind.Destructive -> scheme.error
        else -> scheme.onSurface
    }
    val fillColor = when {
        action.preferred && action.enabled -> scheme.primary
        else -> Color.Transparent
    }
    val emphasised = action.preferred || action.kind == WeftAlertActionKind.Cancel
    Box(
        modifier = modifier
            .height(Material3AlertActionHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(fillColor)
            .clickable(
                enabled = action.enabled,
                role = Role.Button,
                onClick = action.onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = action.label,
            modifier = Modifier.padding(horizontal = 8.dp),
            color = labelColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (emphasised) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
