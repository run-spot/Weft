package run.thespot.weft.demo.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The few marks the demo draws itself.
 *
 * Weft's published set is `WeftIcons` in `:weft-core`; this demo still pins a released version that
 * predates it, so it keeps its own five vectors until the pin moves. `WeftBottomNavigation` takes a
 * `WeftNavItem(label, icon: ImageVector)`
 * that the app supplies. Every leaf tints the vector it is given - Montage through a colour filter,
 * Material 3 and MIUIX through `Icon`'s tint - so these paths carry no colour of their own: a black
 * stroke is the one value no leaf can mistake for a token, and each is drawn on the 24 unit
 * viewport every platform bar expects.
 *
 * A real app replaces this object with its own set; the demo keeps four so a bar, a row's leading
 * slot, a screen's own action, and a top bar's data control can show what the contract asks for
 * without adding an icon dependency to the demo build.
 */
public object DemoIcons {

    /** A house: home. */
    public val Home: ImageVector = lineIcon("DemoHome") {
        moveTo(3.5f, 10.5f)
        lineTo(12f, 3.5f)
        lineTo(20.5f, 10.5f)
        moveTo(5.5f, 9f)
        verticalLineTo(20f)
        horizontalLineTo(18.5f)
        verticalLineTo(9f)
        moveTo(9.75f, 20f)
        verticalLineTo(14f)
        horizontalLineTo(14.25f)
        verticalLineTo(20f)
    }

    /** A magnifier: search. */
    public val Search: ImageVector = lineIcon("DemoSearch") {
        moveTo(10.5f, 4f)
        curveTo(14.09f, 4f, 17f, 6.91f, 17f, 10.5f)
        curveTo(17f, 14.09f, 14.09f, 17f, 10.5f, 17f)
        curveTo(6.91f, 17f, 4f, 14.09f, 4f, 10.5f)
        curveTo(4f, 6.91f, 6.91f, 4f, 10.5f, 4f)
        close()
        moveTo(15.1f, 15.1f)
        lineTo(20.5f, 20.5f)
    }

    /** A chevron pointing left: back. */
    public val Back: ImageVector = lineIcon("DemoBack") {
        moveTo(14.5f, 4.5f)
        lineTo(7f, 12f)
        lineTo(14.5f, 19.5f)
    }

    /** A head over shoulders: my page. */
    public val Profile: ImageVector = lineIcon("DemoProfile") {
        moveTo(12f, 5f)
        curveTo(13.93f, 5f, 15.5f, 6.57f, 15.5f, 8.5f)
        curveTo(15.5f, 10.43f, 13.93f, 12f, 12f, 12f)
        curveTo(10.07f, 12f, 8.5f, 10.43f, 8.5f, 8.5f)
        curveTo(8.5f, 6.57f, 10.07f, 5f, 12f, 5f)
        close()
        moveTo(5f, 20f)
        curveTo(5f, 16.13f, 8.13f, 13f, 12f, 13f)
        curveTo(15.87f, 13f, 19f, 16.13f, 19f, 20f)
    }

    /** Three dots: more, the overflow of a bar. */
    public val More: ImageVector = lineIcon("DemoMore") {
        moveTo(6f, 11.9f)
        lineTo(6f, 12.1f)
        moveTo(12f, 11.9f)
        lineTo(12f, 12.1f)
        moveTo(18f, 11.9f)
        lineTo(18f, 12.1f)
    }
}

/** A 24 dp stroked vector; the stroke is what the leaf tints. */
private fun lineIcon(
    name: String,
    pathBuilder: PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = pathBuilder,
    )
}.build()
