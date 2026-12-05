package run.thespot.weft.demo.core

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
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
 * The frame every demo screen uses: a top bar with a back action, an optional fixed viewport, and
 * one scrollable control panel.
 *
 * PR #40's rule - every screen sits in a scrollable frame - is kept here once instead of in each
 * feature module, and [WeftScaffold] keeps the content clear of the status bar, cutout, and gesture
 * bar.
 *
 * A screen that hosts a native surface (map, web view, 3D scene) passes [viewport]. The viewport
 * keeps a share of the height and does not scroll, so the native surface never scrolls out of view
 * and never swallows the page's own scroll gesture: only the panel beside it scrolls. Without a
 * viewport the whole page scrolls, which is what the text-only demos want.
 */
@Composable
public fun DemoPage(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewport: (@Composable BoxScope.() -> Unit)? = null,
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
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (viewport != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(ViewportWeight)
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
                ) {
                    viewport()
                }
            }
            Column(
                modifier = Modifier
                    .weight(if (viewport != null) PanelWeight else 1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        top = if (viewport != null) 4.dp else 12.dp,
                        end = 16.dp,
                        bottom = 12.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (subtitle != null) {
                    WeftText(subtitle, role = WeftTextRole.Caption)
                }
                content()
            }
        }
    }
}

/** Share of the page height the fixed viewport takes when a screen passes one. */
private const val ViewportWeight = 0.42f

/** Share the scrollable control panel takes beside a viewport. */
private const val PanelWeight = 0.58f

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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Tone of a [DemoPill], resolved against the active design system's colors. */
public enum class DemoTone { Success, Notice, Error, Neutral }

/**
 * A small status pill drawn from the theme tokens rather than hard-coded colours.
 *
 * Long platform messages wrap to at most two lines and ellipsize, so a failure report does not turn
 * one pill into a wall of text.
 */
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
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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

@Preview
@Composable
private fun DemoPagePreview() {
    DemoPreview {
        DemoPage(
            title = "Demo page",
            subtitle = "The fixed viewport stays put while the panel below it scrolls.",
            onBack = {},
            viewport = {
                WeftSurface(
                    modifier = Modifier.fillMaxSize(),
                    shape = LocalWeftTheme.current.shapes.large,
                ) {
                    WeftText("native surface", modifier = Modifier.padding(16.dp))
                }
            },
        ) {
            DemoCard(title = "Panel", caption = "Everything below the viewport scrolls.") {
                DemoValueRow("layout", "viewport 42% · panel 58%")
                Spacer(Modifier.height(8.dp))
                WeftButton(
                    text = "An action",
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            DemoCard(title = "Status") {
                DemoStatusRow("example", "ok", DemoTone.Success)
            }
        }
    }
}
