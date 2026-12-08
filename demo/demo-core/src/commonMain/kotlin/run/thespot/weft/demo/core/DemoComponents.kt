package run.thespot.weft.demo.core

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftDivider
import run.thespot.weft.core.designsystem.WeftScaffold
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.designsystem.WeftTopBar

/**
 * The frame every demo screen uses: a top bar with a back action, an optional fixed viewport, one
 * scrollable control panel, and an optional action bar pinned to the bottom edge.
 *
 * PR #40's rule - every screen sits in a scrollable frame - is kept here once instead of in each
 * feature module, and [WeftScaffold] keeps the content clear of the status bar, cutout, and gesture
 * bar.
 *
 * A screen that hosts a native surface (map, web view, 3D scene) passes [viewport]. The viewport
 * keeps a share of the height and does not scroll, so the native surface never scrolls out of view
 * and never swallows the page's own scroll gesture: only the panel beside it scrolls. Without a
 * viewport the whole page scrolls, which is what the text-only demos want.
 *
 * A screen whose main action the user starts here passes [bottomBar]. The action bar sits outside
 * the panel, so the action stays where the finger is while the panel scrolls; a screen with a
 * viewport hands the action bar the height the panel gave up.
 *
 * A screen whose surface carries the page - the map's bound, the game scene - passes a larger
 * [viewportShare]; the scene then reads as the page and the controls as the sheet under it, which
 * is the shape those screens have in a Korean app.
 */
@Composable
public fun DemoPage(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewport: (@Composable BoxScope.() -> Unit)? = null,
    viewportShare: Float = DefaultViewportShare,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    require(viewportShare > 0f && viewportShare < 1f - ActionBarShare) {
        "viewportShare must leave the panel and the action bar room, was $viewportShare"
    }
    val panelWeight = 1f - viewportShare - if (bottomBar == null) 0f else ActionBarShare
    WeftScaffold(
        topBar = {
            WeftTopBar(
                title = title,
                navigationIcon = { DemoBackButton(onBack = onBack) },
            )
        },
        bottomBar = bottomBar,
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
                        .weight(viewportShare)
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
                ) {
                    viewport()
                }
            }
            Column(
                modifier = Modifier
                    .weight(if (viewport != null) panelWeight else 1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        // The subtitle belongs to the bar, not to the body: it starts one line under
                        // the top bar instead of a card's gap below it, so it reads as the title's
                        // second line rather than as the first paragraph.
                        top = if (subtitle != null || viewport != null) 4.dp else 12.dp,
                        end = 16.dp,
                        bottom = 12.dp,
                    ),
            ) {
                if (subtitle != null) {
                    WeftText(
                        text = subtitle,
                        role = WeftTextRole.Caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    content()
                }
            }
        }
    }
}

/** Share of the page height the fixed viewport takes by default when a screen passes one. */
private const val DefaultViewportShare = 0.42f

/**
 * Share the panel gives up when the page also pins a [DemoPage] action bar, so the action bar comes
 * out of the panel's share instead of squeezing the native surface.
 */
private const val ActionBarShare = 0.08f

/** Side of the top bar's back action; the platform's minimum touch target. */
private val BackActionSize = 48.dp

/**
 * The top bar's back action: the `‹` glyph in a square that does not take the title's width.
 *
 * A `Back` label takes the first 40dp of the title's line in a 56dp bar, and the design system's
 * text button keeps its own hit area at the label's size. This action owns its click across the
 * square, carries the spoken label the glyph cannot, and asks for the 48dp target - a bar keeps it
 * at whatever height its slot allows.
 */
@Composable
public fun DemoBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(BackActionSize)
            .clickable(role = Role.Button, onClick = onBack)
            .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
    ) {
        WeftText("‹", role = WeftTextRole.Title)
    }
}

/**
 * A titled card. [WeftCard] already applies the installed design system's own padding.
 *
 * [caption] is one sentence saying what the card is. [details] holds the part a reader asks for only
 * once - why the platform behaves this way, what a real app has to supply - behind a `Show details`
 * row, so twelve screens of explanation stop being twelve screens of scrolling.
 */
@Composable
public fun DemoCard(
    title: String? = null,
    caption: String? = null,
    details: String? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }
    WeftCard(modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            WeftText(title, role = WeftTextRole.Title)
            Spacer(Modifier.height(8.dp))
        }
        if (caption != null) {
            WeftText(caption, role = WeftTextRole.Caption)
            Spacer(Modifier.height(if (details == null) 10.dp else 2.dp))
        }
        if (details != null) {
            DemoDetailsToggle(expanded = expanded, onToggle = { expanded = !expanded })
            if (expanded) {
                Spacer(Modifier.height(4.dp))
                WeftText(details, role = WeftTextRole.Caption)
            }
            Spacer(Modifier.height(8.dp))
        }
        content()
    }
}

/**
 * The `Show details` row a [DemoCard] folds its long explanation behind.
 *
 * It is a row of its own rather than a text button because the design system's text variant keeps
 * its hit area at the label's size; this row owns 48dp of height and the whole width.
 */
@Composable
private fun DemoDetailsToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val theme = LocalWeftTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeftText(
            text = if (expanded) "Hide details" else "Show details",
            role = WeftTextRole.Label,
            color = theme.colors.primary,
        )
    }
}

/**
 * A label/value row used by the status readouts.
 *
 * The label names the field on the left and the value sits at the row's right edge, so a column of
 * readouts lines up on one edge the way a Korean app's spec sheet does - a value that grows (a byte
 * count, a transaction id) extends left instead of pushing its own label. The label keeps the muted
 * text colour and the value the strong one, so the two differ by weight rather than by size alone.
 *
 * A value wraps to at most three lines before it ellipsizes: two lines cut an identifier in half,
 * and a reader cannot copy what is not shown.
 */
@Composable
public fun DemoValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val theme = LocalWeftTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeftText(label, role = WeftTextRole.Label, color = theme.colors.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        WeftText(
            text = value,
            role = WeftTextRole.Label,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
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
            viewportShare = 0.52f,
            viewport = {
                WeftSurface(
                    modifier = Modifier.fillMaxSize(),
                    shape = LocalWeftTheme.current.shapes.large,
                ) {
                    WeftText("native surface", modifier = Modifier.padding(16.dp))
                }
            },
            bottomBar = {
                WeftSurface(color = LocalWeftTheme.current.colors.surface) {
                    Column {
                        WeftDivider()
                        WeftButton(
                            text = "The page's main action",
                            onClick = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            },
        ) {
            DemoCard(
                title = "Panel",
                caption = "Everything below the viewport scrolls.",
                details = "The action bar takes its height from this panel, never from the viewport, " +
                    "so a fixed surface keeps the size it was given.",
            ) {
                DemoValueRow("layout", "viewport 52% · panel 40% with the action bar")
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
