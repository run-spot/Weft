@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import kotlinx.cinterop.ExperimentalForeignApi
import run.thespot.weft.core.designsystem.LocalWeftBarLeavingScene
import run.thespot.weft.core.designsystem.WeftTopBarItem
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftGlassTopBarView

/**
 * Draws the Montage top bar as an iOS 26 `UIGlassEffect` material, and reports whether it did.
 *
 * The material has to sit above the Compose canvas to refract the screen behind it, so the bar's
 * content is UIKit's: this function hands the façade the title, the tinted template icons of the
 * [WeftTopBarItem] data, and the token colours, and `WeftGlassKit` draws the title, the controls,
 * their taps, and their accessibility elements. The Compose row stays the fallback for iOS 16 to
 * 25, for a system whose material the façade does not report, and for an icon that will not
 * rasterize, so a screen never loses its only way back.
 *
 * It also draws the scroll-edge stand-in the design asks for: a gradient of the bar's own colour
 * behind the material. UIKit's `UIScrollEdgeElementContainerInteraction` only observes a
 * `UIScrollView`, and Compose scrolls its own canvas, so a Compose gradient is the closest the bar
 * can get to Apple's fade as content passes under it.
 *
 * A trailing control with a [WeftTopBarItem.menu] becomes a `UIMenu` of that control: UIKit presents
 * it, so its rows, its material and its dismissal are the system's, and the Kotlin side only says
 * which row was chosen. The rows travel one call at a time, like the controls, and each row keeps its
 * label, its enabled and destructive state, its selected state, and its rasterized icon.
 *
 * A [subtitle] travels the same way: it is a string and a point size rather than a composable,
 * because the line is a second `UILabel` inside the material and the bar reserves its height for it.
 */
@Composable
internal actual fun WeftGlassTopBar(
    title: String,
    leading: WeftTopBarItem?,
    actions: List<WeftTopBarItem>,
    subtitle: String?,
    modifier: Modifier,
): Boolean {
    val latestLeading by rememberUpdatedState(leading)
    val latestActions by rememberUpdatedState(actions)
    // The view is created once per bar so the glass material, its control views, and their taps
    // survive recomposition. On iOS 16 to 25 it reports no glass and the caller keeps its row.
    val bar = remember {
        WeftGlassTopBarView(
            { latestLeading?.takeIf { item -> item.enabled }?.onClick?.invoke() },
            { index ->
                latestActions.getOrNull(index)
                    ?.takeIf { item -> item.enabled }
                    ?.onClick
                    ?.invoke()
            },
            { action, row ->
                latestActions.getOrNull(action)
                    ?.takeIf { item -> item.enabled }
                    ?.menu
                    ?.getOrNull(row)
                    ?.onClick
                    ?.invoke()
            },
        )
    }
    if (!bar.hasGlass) return false

    val leadingImage = leading?.let { item -> rememberGlassTemplateImage(item.icon) }
    if (leading != null && leadingImage == null) return false
    val actionImages = actions.map { item -> rememberGlassTemplateImage(item.icon) }
    if (actionImages.any { image -> image == null }) return false
    // A menu row's icon is optional, and a row without one is text only: no rasterized image is asked
    // for it, so an icon that cannot rasterize costs that row its glyph rather than the whole bar.
    val menuImages = actions.map { item ->
        item.menu?.map { row -> row.icon?.let { icon -> rememberGlassTemplateImage(icon) } }
    }

    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    val density = LocalDensity.current
    // The bar reaches the window edge, so the status-bar inset belongs inside its material rather
    // than above it; Compose hands it over in points, which is what UIKit lays out in.
    val topInset = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    // Montage's title size carries the token's sp value; a style with no size of its own falls back
    // to 20 sp rather than handing UIKit a NaN point size.
    val titleSize = typography.title1Bold.fontSize.value
        .takeIf { size -> size.isFinite() && size > 0f } ?: 20f
    // The subtitle is the bar's caption role, with the same guard against a token that carries no
    // size of its own.
    val subtitleSize = typography.caption1Regular.fontSize.value
        .takeIf { size -> size.isFinite() && size > 0f } ?: 12f

    // A glass bar is a platform view above the Compose canvas, so a scene's transition cannot fade
    // it the way it fades a Compose row. When the host says this scene is leaving, the bar fades
    // itself: the animated value goes on the gradient Compose draws and on the view's own alpha,
    // which is the one property UIKit still applies to an interop view.
    val leavingScene = LocalWeftBarLeavingScene.current
    val sceneExitAlpha by animateFloatAsState(
        targetValue = if (leavingScene) 0f else 1f,
        animationSpec = tween(durationMillis = WeftGlassBarSceneExitMillis),
        label = "weftGlassTopBarSceneExit",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(montageTopBarHeight(subtitle) + topInset),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                // The gradient is Compose's, so it fades on its own; the material above it is the
                // view's, and its alpha is set from the same value below.
                .graphicsLayer { alpha = sceneExitAlpha }
                .background(
                    Brush.verticalGradient(
                        0f to colors.backgroundNormalNormal.copy(alpha = 0.85f),
                        1f to colors.backgroundNormalNormal.copy(alpha = 0f),
                    ),
                ),
        )
        UIKitView(
            factory = { bar },
            modifier = Modifier.matchParentSize(),
            update = { view ->
                view.alpha = sceneExitAlpha.toDouble()
                view.updateTextWithTitle(
                    title,
                    titleSize.toDouble(),
                    subtitle,
                    subtitleSize.toDouble(),
                    topInset.value.toDouble(),
                    colors.labelNormal.toUiColor(),
                    colors.labelAlternative.toUiColor(),
                )
                view.updateLeadingWithIcon(
                    leadingImage,
                    leading?.contentDescription,
                    leading?.enabled ?: false,
                    colors.labelNormal.toUiColor(),
                    colors.labelDisable.toUiColor(),
                )
                view.resetActions()
                actions.forEachIndexed { index, item ->
                    val icon = actionImages[index] ?: return@forEachIndexed
                    val menu = item.menu
                    if (menu == null) {
                        view.appendActionWithIcon(icon, item.contentDescription, item.enabled)
                    } else {
                        // A control whose menu is its whole purpose opens it on a tap; a control with
                        // an action of its own opens it on a long press, the way a system bar button
                        // with a primary action and a menu behaves.
                        view.appendMenuActionWithIcon(
                            icon,
                            item.contentDescription,
                            item.enabled,
                            item.onClick == null,
                        )
                        val images = menuImages.getOrNull(index)
                        menu.forEachIndexed { row, entry ->
                            view.appendMenuRowForAction(
                                index.toInt(),
                                entry.label,
                                entry.enabled,
                                entry.destructive,
                                entry.selected,
                                images?.getOrNull(row),
                            )
                        }
                    }
                }
            },
            properties = UIKitInteropProperties(placedAsOverlay = true),
        )
    }
    return true
}
