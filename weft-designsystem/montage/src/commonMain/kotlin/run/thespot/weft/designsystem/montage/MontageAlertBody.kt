package run.thespot.weft.designsystem.montage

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.window.Dialog
import com.wanted.android.wanted.design.input.textinput.textfield.WantedTextField
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertActionKind
import run.thespot.weft.core.designsystem.WeftAlertTextField

/**
 * The height of one action capsule, in dp.
 *
 * The system alert measures an action at 48 pt, so the Compose path draws the same and an alert does
 * not change weight between platforms. `WeftAlertMetrics.actionHeight` in `WeftGlassKit` carries the
 * same number for the native path, and its test pins the value.
 */
internal val MontageAlertActionHeight = 48.dp

/**
 * The Compose alert of the Montage leaf: the same 20 dp elevated card the leaf's [dialog] draws, with
 * the alert's data in it.
 *
 * This is the fallback path — every iOS version presents the system's alert instead — so it is what
 * Android, Desktop, Web, and a screen that is not in a window yet draw. It is drawn from the same
 * values the native alert receives, so the two never disagree about which actions exist, which one is
 * destructive, or which field is masked.
 *
 * The actions sit in a row of two when there are two or fewer, and in a single column from three up,
 * which is the layout the system alert uses. The keyboard inset is applied to the card, so a field in
 * an alert is never covered by the keyboard — something the slot-based [dialog] leaves to the screen.
 */
@Composable
internal fun MontageAlertBody(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    textFields: List<WeftAlertTextField>,
    actions: List<WeftAlertAction>,
    modifier: Modifier,
) {
    if (!visible) return
    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier = modifier
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.backgroundElevatedNormal)
                .imePadding()
                .padding(20.dp),
        ) {
            if (title != null) {
                BasicText(
                    text = title,
                    style = typography.title1Bold.copy(color = colors.labelNormal),
                )
            }
            if (message != null) {
                if (title != null) Spacer(Modifier.height(8.dp))
                BasicText(
                    text = message,
                    style = typography.body1ReadingRegular.copy(color = colors.labelAlternative),
                )
            }
            if (textFields.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                textFields.forEach { field ->
                    WantedTextField(
                        text = field.value,
                        onValueChange = field.onValueChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = field.placeholder,
                        maxLines = 1,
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
            MontageAlertActions(actions)
        }
    }
}

@Composable
private fun MontageAlertActions(actions: List<WeftAlertAction>) {
    if (actions.size <= 2) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { action ->
                MontageAlertActionCapsule(action, Modifier.weight(1f))
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions.forEach { action ->
                MontageAlertActionCapsule(action, Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * One action of the Compose alert, drawn as a capsule.
 *
 * The kind chooses the label colour, the way the system alert's style does: an ordinary action reads
 * in the normal label colour, a cancel action in the primary colour, and a destructive action in the
 * error colour. A preferred action is filled with the primary colour rather than merely emphasised,
 * because this path has no hardware Return key to point at. A disabled action keeps its colour family
 * but drops to the disabled colour, ignores taps, and stays out of the accessibility tree as a button.
 */
@Composable
private fun MontageAlertActionCapsule(action: WeftAlertAction, modifier: Modifier) {
    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    val labelColor = when {
        !action.enabled -> colors.labelDisable
        action.preferred -> colors.staticWhite
        action.kind == WeftAlertActionKind.Cancel -> colors.primaryNormal
        action.kind == WeftAlertActionKind.Destructive -> colors.statusNegative
        else -> colors.labelNormal
    }
    val fillColor = when {
        action.preferred && action.enabled -> colors.primaryNormal
        else -> Color.Transparent
    }
    val base = typography.label1Medium
    val emphasised = action.preferred || action.kind == WeftAlertActionKind.Cancel
    Box(
        modifier = modifier
            .height(MontageAlertActionHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(fillColor)
            .clickable(
                enabled = action.enabled,
                role = Role.Button,
                onClick = action.onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = action.label,
            style = base.copy(
                color = labelColor,
                fontWeight = if (emphasised) FontWeight.Bold else base.fontWeight,
                textAlign = TextAlign.Center,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
