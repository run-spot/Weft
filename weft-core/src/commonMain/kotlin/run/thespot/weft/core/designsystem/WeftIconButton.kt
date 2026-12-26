package run.thespot.weft.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A single labelled action. Montage renders [WeftButtonVariant.Glass] with UIKit on iOS 26+
 * when available. Other platforms use a raised circular button with the installed theme.
 */
@Composable
public fun WeftIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: WeftButtonVariant = WeftButtonVariant.Text,
) {
    require(contentDescription.isNotBlank()) { "An icon button needs an accessible label." }
    designSystem().iconButton(icon, contentDescription, onClick, modifier, enabled, variant)
}

/** Shared renderer for design-system implementations without a native button for this variant. */
public object WeftIconButtonDefaults {
    @Composable
    public fun Content(
        icon: ImageVector,
        label: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    ) {
        val colors = LocalWeftTheme.current.colors
        val primary = variant == WeftButtonVariant.Primary
        val foreground = if (primary) colors.onPrimary else colors.onSurface
        val background = when (variant) {
            WeftButtonVariant.Primary -> colors.primary
            WeftButtonVariant.Text -> Color.Transparent
            else -> colors.surface
        }
        val frame = when (variant) {
            WeftButtonVariant.Glass -> Modifier.shadow(5.dp, CircleShape)
                .border(1.dp, colors.onSurface.copy(alpha = .1f), CircleShape)
            WeftButtonVariant.Secondary -> Modifier.border(1.dp, colors.outline, CircleShape)
            else -> Modifier
        }
        Box(
            modifier.size(44.dp).then(frame).clip(CircleShape).background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Image(icon, null, Modifier.size(20.dp), alpha = if (enabled) 1f else .38f,
                colorFilter = ColorFilter.tint(foreground))
        }
    }
}
