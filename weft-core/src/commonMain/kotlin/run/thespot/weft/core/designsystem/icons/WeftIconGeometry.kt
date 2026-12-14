package run.thespot.weft.core.designsystem.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The stroke width every [WeftIcons] mark is drawn with, in viewport units.
 *
 * Lucide's own files use `2`, but the marks a Weft app draws beside one of these — the chevron a
 * row renders, the demo's own vectors — use `1.8f`. A set at `2` would put two thicknesses in the
 * same bar, so the set takes the thinner value and every mark shares it.
 */
internal const val WeftIconStrokeWidth: Float = 1.8f

/** The side of the square every [WeftIcons] mark is drawn in, in dp and in viewport units. */
internal val WeftIconSize = 24.dp

/**
 * Builds one [WeftIcons] mark: a 24 dp square on a 24 unit grid, stroked in black at
 * [WeftIconStrokeWidth] with round caps and joins, and no fill.
 *
 * The stroke is black rather than a token colour because a [ImageVector] is a plain value: a colour
 * baked into it cannot follow a theme or a dark mode. The leaf that draws the vector tints it with
 * the colour the screen asks for, which is what `Icon` and `Image` already do with a
 * `ColorFilter`.
 *
 * @param name the vector's name, which is also the name a renderer reports in diagnostics.
 * @param autoMirror whether the mark flips in a right-to-left layout. Only two marks in the set do:
 *   a back chevron and the chevron that follows it, whose direction is the layout's, not the
 *   picture's.
 */
internal fun weftIcon(
    name: String,
    autoMirror: Boolean = false,
    pathBuilder: PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = WeftIconSize,
    defaultHeight = WeftIconSize,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror,
).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = WeftIconStrokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = pathBuilder,
    )
}.build()
