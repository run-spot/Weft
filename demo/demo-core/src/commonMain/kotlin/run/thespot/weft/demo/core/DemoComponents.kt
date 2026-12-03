package run.thespot.weft.demo.core

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftScaffold
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.designsystem.WeftTopBar

/**
 * The frame every demo screen uses: a top bar with a back action and one scrollable column.
 *
 * PR #40's rule - every screen sits in a scrollable frame - is kept here once instead of in each
 * feature module, and [WeftScaffold] keeps the content clear of the status bar, cutout, and gesture
 * bar.
 */
@Composable
public fun DemoPage(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    WeftScaffold(
        topBar = {
            WeftTopBar(
                title = title,
                navigationIcon = {
                    WeftButton(
                        text = "Back",
                        onClick = onBack,
                        variant = WeftButtonVariant.Text,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (subtitle != null) {
                WeftText(subtitle, role = WeftTextRole.Caption)
            }
            content()
        }
    }
}

/** A titled card. [WeftCard] already applies the installed design system's own padding. */
@Composable
public fun DemoCard(
    title: String? = null,
    caption: String? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    WeftCard(modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            WeftText(title, role = WeftTextRole.Title)
            Spacer(Modifier.height(8.dp))
        }
        if (caption != null) {
            WeftText(caption, role = WeftTextRole.Caption)
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

/** A label/value row used by the status readouts. */
@Composable
public fun DemoValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeftText(label, role = WeftTextRole.Label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        WeftText(
            text = value,
            role = WeftTextRole.Caption,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Tone of a [DemoPill], resolved against the active design system's colors. */
public enum class DemoTone { Success, Notice, Error, Neutral }

/** A small status pill drawn from the theme tokens rather than hard-coded colours. */
@Composable
public fun DemoPill(
    label: String,
    tone: DemoTone = DemoTone.Neutral,
) {
    val theme = LocalWeftTheme.current
    val color = when (tone) {
        DemoTone.Success -> theme.colors.success
        DemoTone.Notice -> theme.colors.secondary
        DemoTone.Error -> theme.colors.error
        DemoTone.Neutral -> theme.colors.onSurfaceVariant
    }
    WeftSurface(
        color = color.copy(alpha = 0.12f),
        shape = theme.shapes.pill,
    ) {
        WeftText(
            text = label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            role = WeftTextRole.Label,
            color = color,
        )
    }
}

/** A row with a label on the left and one or more [DemoPill]s on the right. */
@Composable
public fun DemoStatusRow(
    label: String,
    status: String,
    tone: DemoTone = DemoTone.Neutral,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeftText(label, role = WeftTextRole.Label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        DemoPill(status, tone)
    }
}
