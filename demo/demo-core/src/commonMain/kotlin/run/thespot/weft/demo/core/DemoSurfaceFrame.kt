package run.thespot.weft.demo.core

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.WeftPersistentSheet
import run.thespot.weft.core.designsystem.WeftScaffold
import run.thespot.weft.core.designsystem.WeftTopBar
import run.thespot.weft.core.designsystem.WeftTopBarItem

/** Height of a [DemoSurfacePage] sheet's collapsed band when a screen names none. */
private val DefaultPeekHeight = 96.dp

/** Side inset the sheet's own content keeps from the screen edge. */
private val SheetInset = 16.dp

/**
 * The frame a screen uses when a surface carries the page: the surface fills the screen and the
 * controls sit in a persistent sheet over it.
 *
 * [DemoPage] gives a surface a share of the height and puts the panel beside it, which is the shape
 * for a screen whose panel is the work. A map or a game scene is the other case: the surface is the
 * page, the controls are a judgement about what the surface shows, and they belong within a thumb's
 * reach of the bottom edge. Here [surface] takes the whole area under the top bar and [sheet] is
 * drawn over it, so a drag on the surface keeps working everywhere the sheet does not cover and the
 * screen never scrolls the surface away.
 *
 * [sheet] is laid out from the handle downwards, and the sheet rests [peekHeight] above the bottom
 * edge while collapsed. The collapsed band is the sheet's *last* block, not its first: v1 measures
 * the content and slides it down by its own height minus the peek, so a screen puts the one line a
 * reader should see before dragging - a provider and a zoom, a scene and its frames - at the end of
 * [sheet], and everything above it is what expanding reveals.
 *
 * [peekHeight] is measured from the bottom of the screen and includes the navigation-bar inset the
 * sheet draws, so a band that should show one line of text needs the inset added to the line's height.
 */
@Composable
public fun DemoSurfacePage(
    title: String,
    onBack: () -> Unit,
    sheetExpanded: Boolean,
    onSheetExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    peekHeight: Dp = DefaultPeekHeight,
    surface: @Composable BoxScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    WeftScaffold(
        topBar = {
            WeftTopBar(
                title = title,
                leading = WeftTopBarItem(DemoIcons.Back, "Back", onClick = onBack),
            )
        },
    ) { innerPadding ->
        // Only the top inset is taken from the scaffold: the sheet draws its own navigation-bar
        // padding, so a scaffold inset under it would lift the sheet off the gesture bar and leave a
        // strip of the surface showing below it. The surface runs edge to edge on purpose.
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            surface()
            WeftPersistentSheet(
                expanded = sheetExpanded,
                onExpandedChange = onSheetExpandedChange,
                modifier = Modifier.align(Alignment.BottomCenter),
                peekHeight = peekHeight,
            ) {
                Column(
                    modifier = Modifier.padding(
                        start = SheetInset,
                        end = SheetInset,
                        bottom = 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    sheet()
                }
            }
        }
    }
}
