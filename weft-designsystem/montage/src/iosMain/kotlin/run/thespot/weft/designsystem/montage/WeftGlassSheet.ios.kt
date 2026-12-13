@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftThemeProvider
import swiftPMImport.run.thespot.weft.weft.designsystem.montage.WeftGlassSheetPresenter

/**
 * Presents the Montage bottom sheet as an iOS 26 page sheet and hosts its content in a nested
 * Compose scene, reporting whether it did.
 *
 * The system sheet supplies the Liquid Glass material itself (Apple asks apps not to give a sheet a
 * custom background), and the content is a child `ComposeUIViewController` so Compose draws inside
 * the sheet rather than under it. The child is a second composition: it re-provides the runtime and
 * theme through [WeftApp], and the content lambda is read through a state so a recomposition of the
 * screen reaches it. State created inside `content` lives in the sheet's scene and ends when the
 * sheet closes, which matches the Compose sheet's lifetime.
 *
 * The height the child measures becomes the sheet's one custom detent, so a short sheet stays short
 * instead of always taking half the screen; until the first measure the sheet opens at
 * [MontageSheetInitialHeightFraction] of the system's maximum detent. Content that fills the
 * height it is given (a `LazyColumn` without a bounded height, for example) therefore reaches the
 * maximum detent and must scroll inside the sheet.
 *
 * Two behaviours differ from the Compose sheet, both by decision rather than omission, and are
 * documented on `WeftBottomSheet`:
 *
 * - a tap on the dimmed screen behind the sheet does not dismiss it, because a page sheet has no
 *   public tap-outside dismissal; the grabber and a downward swipe do, and both reach
 *   `onDismissRequest`;
 * - the keyboard's overlap is reported through `onKeyboardOverlap` instead of moving the scene: the
 *   nested composition already receives Compose's IME insets, and moving it here as well would
 *   shift a focused field twice.
 *
 * `modifier` is unused: a presented sheet is sized by the system, not by the caller's layout, so the
 * Compose sheet's modifier has nothing to attach to on this path.
 */
@Composable
internal actual fun WeftGlassSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
): Boolean {
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val presenter = remember { WeftGlassSheetPresenter({ latestDismiss() }) }
    // Before iOS 26 the system sheet has no Liquid Glass; the caller keeps the Compose sheet, so a
    // screen's dismissal behaviour does not change on a system the material is not from.
    if (!presenter.hasGlass) return false

    val weft = LocalWeft.current
    val isDark = LocalWeftTheme.current.isDark
    val latestIsDark by rememberUpdatedState(isDark)
    val latestContent by rememberUpdatedState(content)
    val scene = remember {
        ComposeUIViewController {
            WeftApp(weft) {
                WeftThemeProvider(isDarkTheme = latestIsDark) {
                    val density = LocalDensity.current
                    var measuredHeightPx by remember { mutableStateOf(0) }
                    LaunchedEffect(measuredHeightPx) {
                        val px = measuredHeightPx
                        if (px > 0) {
                            presenter.updateContentHeight(with(density) { px.toDp().value.toDouble() })
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size -> measuredHeightPx = size.height }
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    ) {
                        latestContent()
                    }
                }
            }
        }
    }

    SideEffect {
        scene.overrideUserInterfaceStyle = isDark.toUiUserInterfaceStyle()
        if (visible) {
            val host = topWeftViewController() ?: return@SideEffect
            presenter.presentContent(
                scene,
                host,
                MontageSheetInitialHeightFraction,
                MontageSheetCornerRadius,
                true,
            )
        } else {
            presenter.dismissAnimated(true)
        }
    }
    return true
}

/** The corner radius the Compose sheet draws with, handed to the system sheet as points. */
private const val MontageSheetCornerRadius = 20.0

/**
 * The fraction of the tallest detent the sheet opens at, until its content reports the height it
 * measured. Opening mid-height keeps the first frame from being a sliver that jumps once the scene
 * lays out.
 */
private const val MontageSheetInitialHeightFraction = 0.5

/**
 * The controller a sheet is presented from: the topmost one of the key window, so a screen that
 * already has a dialog or another sheet on top still opens this one above it.
 *
 * Shared with the action sheet's and the alert's iOS actuals, which present from the same
 * controller for the same reason.
 */
internal fun topWeftViewController(): UIViewController? {
    val scenes = UIApplication.sharedApplication.connectedScenes
    val keyWindow = scenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { window -> window.isKeyWindow() }
        ?: @Suppress("DEPRECATION") UIApplication.sharedApplication.keyWindow
    var current = keyWindow?.rootViewController ?: return null
    while (true) {
        val presented = current.presentedViewController ?: return current
        current = presented
    }
}
