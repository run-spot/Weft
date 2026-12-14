package run.thespot.weft.designsystem.montage

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.animation.core.animateDpAsState
import com.wanted.android.wanted.design.actions.button.WantedOutlinedButton
import com.wanted.android.wanted.design.actions.button.WantedSolidButton
import com.wanted.android.wanted.design.actions.button.textbutton.WantedTextButton
import com.wanted.android.wanted.design.actions.chip.WantedChip
import com.wanted.android.wanted.design.actions.chip.WantedChipContract.ChipSize
import com.wanted.android.wanted.design.actions.chip.WantedChipContract.ChipVariant
import com.wanted.android.wanted.design.actions.chip.WantedChipDefaults
import com.wanted.android.wanted.design.bottombar.WantedBottomAppBarDefaults
import com.wanted.android.wanted.design.contents.listcell.WantedListCell
import com.wanted.android.wanted.design.feedback.fallback.WantedFallbackButtonVariant
import com.wanted.android.wanted.design.feedback.fallback.WantedFallbackView
import com.wanted.android.wanted.design.input.textinput.textfield.WantedTextField
import com.wanted.android.wanted.design.loading.skeleton.WantedSkeletonRectangle
import com.wanted.android.wanted.design.navigations.topbar.WantedTopAppBarDefaults
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import com.wanted.android.wanted.design.theme.WantedTypography as MontageTypography
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftHealthCheck
import run.thespot.weft.core.WeftPlugin
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertTextField
import run.thespot.weft.core.designsystem.WeftActionSheetItem
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftColors
import run.thespot.weft.core.designsystem.WeftDesignSystem
import run.thespot.weft.core.designsystem.WeftDesignSystemConfig
import run.thespot.weft.core.designsystem.WeftMenuItem
import run.thespot.weft.core.designsystem.WeftNavItem
import run.thespot.weft.core.designsystem.WeftShapes
import run.thespot.weft.core.designsystem.WeftSnackbarData
import run.thespot.weft.core.designsystem.WeftSpacing
import run.thespot.weft.core.designsystem.WeftStateTiming
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.designsystem.WeftTopBarItem
import run.thespot.weft.core.designsystem.WeftTheme
import run.thespot.weft.core.designsystem.WeftTypography
import kotlin.reflect.KClass

/**
 * Montage KMP design system for Weft.
 *
 * ```kotlin
 * Weft {
 *     install(MontageDesignSystem)
 * }
 * ```
 *
 * Montage supplies the color scheme, type scale, and shape tokens, plus its solid, outlined, and
 * text buttons, its text field, its list cell, its chip, its skeleton rectangle, and its fallback
 * view for empty and error states. The remaining primitives (text, switch, card, top bar, divider,
 * surface) are drawn here with Compose foundation, because Montage 0.0.13 does not publish a plain
 * composable for them. Only this module may depend on Montage; an app uses the `Weft*` components
 * from `:weft-core`.
 */
public object MontageDesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class

    override val pluginName: String = "MontageDesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem {
        val config = WeftDesignSystemConfig().apply(block)
        return MontageWeftDesignSystem(config.darkTheme, config.reduceMotion)
    }

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit

    override fun healthCheck(plugin: WeftDesignSystem): List<WeftHealthCheck> = emptyList()
}

private class MontageWeftDesignSystem(
    override val preferredDarkTheme: Boolean?,
    override val reduceMotion: Boolean,
) : WeftDesignSystem {
    override val id: String = "montage"

    override val displayName: String = "Montage KMP"

    @Composable
    override fun provideTheme(isDarkTheme: Boolean, content: @Composable () -> Unit) {
        DesignSystemTheme(isDarkTheme = isDarkTheme, content = content)
    }

    @Composable
    override fun theme(isDarkTheme: Boolean): WeftTheme {
        val colors = DesignSystemTheme.colors
        val typography = DesignSystemTheme.typography
        return MontageTheme(
            isDark = isDarkTheme,
            colors = WeftColors(
                primary = colors.primaryNormal,
                onPrimary = colors.staticWhite,
                secondary = colors.primaryStrong,
                onSecondary = colors.staticWhite,
                background = colors.backgroundNormalNormal,
                onBackground = colors.labelNormal,
                surface = colors.backgroundElevatedNormal,
                onSurface = colors.labelNormal,
                surfaceVariant = colors.backgroundNormalAlternative,
                onSurfaceVariant = colors.labelAlternative,
                outline = colors.lineNormalNeutral,
                error = colors.statusNegative,
                onError = colors.staticWhite,
                success = colors.statusPositive,
                onSuccess = colors.staticWhite,
                disabledContainer = colors.interactionDisable,
                onDisabled = colors.labelDisable,
            ),
            typography = WeftTypography(
                display = typography.display1Bold,
                headline = typography.heading1Bold,
                title = typography.title1Bold,
                body = typography.body1ReadingRegular,
                label = typography.label1Medium,
                caption = typography.caption1Regular,
            ),
            shapes = WeftShapes(
                // Montage's OneIdShapes are 4/4/8 dp; the adapter restates them with foundation
                // shapes so it never needs a Material 3 type on its compile classpath.
                small = RoundedCornerShape(4.dp),
                medium = RoundedCornerShape(8.dp),
                large = RoundedCornerShape(16.dp),
                pill = CircleShape,
            ),
        )
    }

    @Composable
    override fun scaffold(
        modifier: Modifier,
        topBar: (@Composable () -> Unit)?,
        bottomBar: (@Composable () -> Unit)?,
        snackbarHost: (@Composable () -> Unit)?,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        // Montage publishes no scaffold, so the frame applies the insets on its own container.
        // A bar sits on the window edge it covers so its own material can reach that edge — the
        // status bar above a top bar, the gesture bar below a bottom bar — and the content runs to
        // the same edge behind it: the bar's measured height comes back through the content slot as
        // padding on that side, so a screen that passes the padding to a list's content scrolls
        // behind the bar while a screen that applies it to its root still ends clear of it. An edge
        // whose bar slot is empty keeps that side's inset on the container, so a first or last row
        // never slides under the status bar or the gesture bar.
        var frameSides = WindowInsetsSides.Horizontal
        if (topBar == null) {
            frameSides += WindowInsetsSides.Top
        }
        if (bottomBar == null) {
            frameSides += WindowInsetsSides.Bottom
        }
        val frameInsets = contentWindowInsets.only(frameSides)
        val barSides = when {
            topBar != null && bottomBar != null -> WindowInsetsSides.Top + WindowInsetsSides.Bottom
            topBar != null -> WindowInsetsSides.Top
            bottomBar != null -> WindowInsetsSides.Bottom
            else -> null
        }
        var topBarHeightPx by remember { mutableIntStateOf(0) }
        var bottomBarHeightPx by remember { mutableIntStateOf(0) }
        val density = LocalDensity.current
        val topBarHeight = with(density) { topBarHeightPx.toDp() }
        val bottomBarHeight = with(density) { bottomBarHeightPx.toDp() }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(DesignSystemTheme.colors.backgroundNormalNormal),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(frameInsets)
                    // The bars own the insets of the edges they cover, so the content subtree sees
                    // them as consumed: a bar a screen draws inside its own content keeps the zero
                    // gap it had before this frame became edge to edge.
                    .then(
                        if (barSides == null) {
                            Modifier
                        } else {
                            Modifier.consumeWindowInsets(contentWindowInsets.only(barSides))
                        },
                    ),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    content(
                        PaddingValues(
                            top = if (topBar == null) 0.dp else topBarHeight,
                            bottom = if (bottomBar == null) 0.dp else bottomBarHeight,
                        ),
                    )
                }
            }
            topBar?.let { bar ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onSizeChanged { size -> topBarHeightPx = size.height },
                ) {
                    bar()
                }
            }
            bottomBar?.let { bar ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { size -> bottomBarHeightPx = size.height },
                ) {
                    bar()
                }
            }
            snackbarHost?.let { host ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // The bar spans the window edge and carries the gesture-bar inset itself, so
                        // a snackbar with a bar measures its bottom gap from the bar and from the
                        // inset once, not twice.
                        .then(if (bottomBar == null) Modifier.navigationBarsPadding() else Modifier)
                        .imePadding()
                        .padding(bottom = 12.dp + if (bottomBar == null) 0.dp else bottomBarHeight),
                ) {
                    host()
                }
            }
        }
    }

    @Composable
    override fun bottomSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        // The hook runs before the visibility check: a native sheet has to stay composed to
        // animate the dismissal it starts when the screen sets `visible = false`. On the native
        // path a tap outside no longer dismisses (a page sheet has no public equivalent); the hook's
        // KDoc records that decision and the one-line rollback.
        if (WeftGlassSheet(visible, onDismissRequest, modifier, content)) return
        if (!visible) return
        val colors = DesignSystemTheme.colors
        // montage-kmp 0.0.13 defines `materialDimmer` as an opaque dark token rather than a
        // translucent scrim; clamp high-alpha values so the underlying screen stays visible.
        val scrimColor = if (colors.materialDimmer.alpha >= 0.85f) {
            colors.materialDimmer.copy(alpha = 0.52f)
        } else {
            colors.materialDimmer
        }
        Box(modifier = modifier.fillMaxSize()) {
            // The scrim is a sibling below the sheet, so a tap on the sheet never reaches it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
                    .clickable(onClick = onDismissRequest),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(colors.backgroundElevatedNormal)
                    .navigationBarsPadding()
                    .padding(20.dp),
                content = content,
            )
        }
    }

    @Composable
    override fun alertDialog(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String?,
        message: String?,
        textFields: List<WeftAlertTextField>,
        actions: List<WeftAlertAction>,
        modifier: Modifier,
    ) {
        // The native path runs before the visibility check for the same reason the sheet hook does:
        // UIKit animates the dismissal a caller starts by setting `visible = false`, so the presenter
        // has to see that state while it is still composed.
        if (WeftNativeAlert(visible, onDismissRequest, title, message, textFields, actions)) {
            return
        }
        MontageAlertBody(visible, onDismissRequest, title, message, textFields, actions, modifier)
    }

    @Composable
    override fun actionSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String?,
        message: String?,
        actions: List<WeftActionSheetItem>,
        cancelLabel: String,
        anchor: Rect?,
        modifier: Modifier,
    ) {
        // The native path runs before the visibility check for the same reason the sheet hook does:
        // UIKit animates the dismissal a caller starts by setting `visible = false`, so the presenter
        // has to see that state while it is still composed.
        if (WeftNativeActionSheet(visible, onDismissRequest, title, message, actions, cancelLabel, anchor)) {
            return
        }
        if (!visible) return
        // No native action sheet on this platform: this leaf's own modal sheet, carrying the action
        // sheet's rows, so a screen keeps the dimming, back handling, and tap-outside dismissal it
        // already knows from `WeftBottomSheet`.
        bottomSheet(visible = true, onDismissRequest = onDismissRequest, modifier = modifier) {
            MontageActionSheetRows(title, message, actions, cancelLabel, onDismissRequest)
        }
    }

    @Composable
    override fun dialog(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String,
        text: String?,
        confirmButton: (@Composable () -> Unit)?,
        dismissButton: (@Composable () -> Unit)?,
        content: (@Composable ColumnScope.() -> Unit)?,
        modifier: Modifier,
    ) {
        if (!visible) return
        val colors = DesignSystemTheme.colors
        Dialog(onDismissRequest = onDismissRequest) {
            Column(
                modifier = modifier
                    .widthIn(max = 560.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.backgroundElevatedNormal)
                    .padding(20.dp),
            ) {
                BasicText(
                    text = title,
                    style = DesignSystemTheme.typography.title1Bold.copy(color = colors.labelNormal),
                )
                if (text != null) {
                    Spacer(Modifier.height(8.dp))
                    BasicText(
                        text = text,
                        style = DesignSystemTheme.typography.body1ReadingRegular
                            .copy(color = colors.labelAlternative),
                    )
                }
                content?.invoke(this)
                if (confirmButton != null || dismissButton != null) {
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dismissButton?.invoke()
                        confirmButton?.invoke()
                    }
                }
            }
        }
    }

    @Composable
    override fun snackbar(
        data: WeftSnackbarData,
        onDismiss: () -> Unit,
        modifier: Modifier,
    ) {
        val colors = DesignSystemTheme.colors
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.backgroundElevatedAlternative)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = data.message,
                modifier = Modifier.weight(1f),
                style = DesignSystemTheme.typography.body2Regular.copy(color = colors.labelNormal),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            data.actionLabel?.let { label ->
                Spacer(Modifier.width(12.dp))
                BasicText(
                    text = label,
                    modifier = Modifier
                        .clickable {
                            data.action?.invoke()
                            onDismiss()
                        }
                        .padding(4.dp),
                    style = DesignSystemTheme.typography.label1Medium
                        .copy(color = colors.primaryNormal),
                )
            }
        }
    }

    @Composable
    override fun text(
        text: String,
        modifier: Modifier,
        role: WeftTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
    ) {
        val style = roleStyle(role, DesignSystemTheme.typography)
        // Montage's type styles carry no colour and BasicText falls back to Color.Black, so an unset
        // colour stayed black in the dark theme. Restate the token instead of passing it through.
        val resolvedColor = if (color == Color.Unspecified) DesignSystemTheme.colors.labelNormal else color
        BasicText(
            text = text,
            modifier = modifier,
            style = style.copy(textAlign = textAlign ?: TextAlign.Unspecified, color = resolvedColor),
            maxLines = maxLines,
            overflow = overflow,
        )
    }

    @Composable
    override fun annotatedText(
        text: AnnotatedString,
        modifier: Modifier,
        role: WeftTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
        inlineContent: Map<String, InlineTextContent>,
        lineBreak: LineBreak,
    ) {
        // BasicText is the one text primitive Montage 0.0.13 does not publish, and it keeps the
        // spans, the inline content, and the paragraph style this contract passes.
        BasicText(
            text = text,
            modifier = modifier,
            style = roleStyle(role, DesignSystemTheme.typography).copy(
                textAlign = textAlign ?: TextAlign.Unspecified,
                color = if (color == Color.Unspecified) DesignSystemTheme.colors.labelNormal else color,
                lineBreak = lineBreak,
            ),
            maxLines = maxLines,
            overflow = overflow,
            inlineContent = inlineContent,
        )
    }

    @Composable
    override fun listItem(
        headline: String,
        modifier: Modifier,
        supporting: String?,
        leading: (@Composable () -> Unit)?,
        trailing: (@Composable () -> Unit)?,
        showsChevron: Boolean,
        divider: Boolean,
        onClick: (() -> Unit)?,
    ) {
        // WantedListCell is the row this contract describes: its own touch area, chevron, and
        // separator, and a click that stays null (and silent) on a static row. fillWidth keeps the
        // row edge to edge with the 20 dp content inset Montage's full-width cells use. The
        // AnnotatedString overload is the one that accepts text styles, so the row can carry
        // Weft's body and caption roles instead of Montage's default cell styles.
        WantedListCell(
            annotatedString = AnnotatedString(headline),
            modifier = modifier,
            annotatedCaption = AnnotatedString(supporting.orEmpty()),
            fillWidth = true,
            divider = divider,
            chevrons = showsChevron,
            titleStyle = roleStyle(WeftTextRole.Body, DesignSystemTheme.typography),
            captionStyle = roleStyle(WeftTextRole.Caption, DesignSystemTheme.typography),
            leadingContent = leading,
            trailingContent = trailing,
            onClick = onClick,
        )
    }

    @Composable
    override fun chip(
        label: String,
        selected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        // A selected chip is Montage's solid variant and an unselected one is outlined, which is
        // how its own filter chips read; isActive drives the label colour of both.
        WantedChip(
            text = label,
            modifier = modifier,
            chipDefault = WantedChipDefaults.getDefault(
                size = ChipSize.Medium,
                variant = if (selected) ChipVariant.Solid else ChipVariant.Outlined,
                isActive = selected,
                isEnable = enabled,
            ),
            onClick = onClick,
        )
    }

    @Composable
    override fun skeleton(modifier: Modifier) {
        // WantedSkeletonRectangle is a rounded fill with Montage's shimmer already applied, and it
        // has no switch for motion. A reader who asked for less gets the same rounded fill at a
        // fixed alpha instead of the shimmer, which keeps the loaded layout's geometry either way.
        if (reduceMotion) {
            Box(
                modifier = modifier.background(
                    DesignSystemTheme.colors.backgroundNormalAlternative.copy(alpha = 0.35f),
                ),
            )
        } else {
            WantedSkeletonRectangle(modifier = modifier)
        }
    }

    @Composable
    override fun stateView(
        title: String,
        body: String?,
        actionLabel: String?,
        onAction: () -> Unit,
        secondaryActionLabel: String?,
        onSecondaryAction: () -> Unit,
        modifier: Modifier,
    ) {
        // WantedFallbackView draws the heading, a description capped at two lines, and one or two
        // buttons; the two-action layout is the horizontal one.
        WantedFallbackView(
            modifier = modifier,
            buttonVariant = if (secondaryActionLabel == null) {
                WantedFallbackButtonVariant.Single
            } else {
                WantedFallbackButtonVariant.Horizontal
            },
            heading = title,
            description = body,
            positive = actionLabel,
            negative = secondaryActionLabel,
            onClickPositive = onAction,
            onClickNegative = onSecondaryAction,
        )
    }

    @Composable
    override fun stateView(
        title: String,
        body: String?,
        icon: ImageVector?,
        actionLabel: String?,
        onAction: () -> Unit,
        secondaryActionLabel: String?,
        onSecondaryAction: () -> Unit,
        modifier: Modifier,
    ) {
        // WantedFallbackView owns the state's typography, spacing, and buttons but publishes no mark
        // slot, so the mark sits above it in one column and the state keeps its Montage shapes below.
        if (icon == null) {
            stateView(title, body, actionLabel, onAction, secondaryActionLabel, onSecondaryAction, modifier)
            return
        }
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = rememberVectorPainter(icon),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                colorFilter = ColorFilter.tint(DesignSystemTheme.colors.labelAlternative),
            )
            Spacer(Modifier.height(12.dp))
            stateView(title, body, actionLabel, onAction, secondaryActionLabel, onSecondaryAction, Modifier)
        }
    }

    @Composable
    override fun loadingOverlay(progress: Float?, message: String?, modifier: Modifier) {
        val colors = DesignSystemTheme.colors
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.backgroundNormalNormal.copy(alpha = WeftStateTiming.OverlayScrimAlpha)),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WeftLoadingRing(
                    progress = progress,
                    trackColor = colors.lineNormalNeutral,
                    indicatorColor = colors.primaryNormal,
                    reduceMotion = reduceMotion,
                )
                if (message != null) {
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        text = message,
                        style = roleStyle(WeftTextRole.Body, DesignSystemTheme.typography).copy(
                            color = colors.labelNormal,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }
    }

    @Composable
    override fun bottomNavigation(
        items: List<WeftNavItem>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        modifier: Modifier,
    ) {
        // The platform's own glass material, where it exists, is drawn by the platform: on iOS 26
        // and newer that is a UIKit bar above the Compose canvas, and every other platform and
        // system version keeps the Compose strip below.
        if (WeftGlassBottomBar(items, selectedIndex, onSelect, modifier)) return
        MontageBottomBar(items, selectedIndex, onSelect, modifier)
    }

    @Composable
    override fun segmentedControl(
        options: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        // iOS 26 and newer draw the system's own segmented control, whose Liquid Glass arrives with
        // the recompile; every other platform and system version keeps the pill below, because the
        // pre-glass system shape is not Montage's.
        if (WeftNativeSegmentedControl(options, selectedIndex, onSelect, modifier, enabled)) return
        MontageSegmentedControl(options, selectedIndex, onSelect, modifier, enabled)
    }

    @Composable
    override fun button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    ) {
        when (variant) {
            // A glass button is a request: iOS 26 and newer draw the system's Liquid Glass button
            // above the Compose canvas, and every other platform and earlier system draws the
            // secondary look, so a map or a camera preview keeps a control the reader can press.
            WeftButtonVariant.Glass -> {
                if (!WeftGlassButton(text, onClick, modifier, enabled)) {
                    WantedOutlinedButton(
                        modifier = modifier,
                        text = text,
                        enabled = enabled,
                        onClick = onClick,
                    )
                }
            }

            WeftButtonVariant.Primary -> WantedSolidButton(
                text = text,
                modifier = modifier,
                enabled = enabled,
                onClick = onClick,
            )

            WeftButtonVariant.Secondary -> WantedOutlinedButton(
                modifier = modifier,
                text = text,
                enabled = enabled,
                onClick = onClick,
            )

            // Montage's text button paints its label in one box and sizes its touch target from a
            // separate padding-only box, so inside a Row it fills the slot its siblings share and
            // only a few dp in the middle are tappable. Measure it with unbounded constraints so the
            // label decides the size, and own the click across that size.
            WeftButtonVariant.Text -> Box(
                modifier = modifier
                    .wrapContentSize(Alignment.Center, unbounded = true)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                WantedTextButton(
                    text = text,
                    enabled = enabled,
                    onClick = onClick,
                )
            }
        }
    }

    @Composable
    override fun textField(
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier,
        placeholder: String,
        enabled: Boolean,
        singleLine: Boolean,
    ) {
        WantedTextField(
            text = value,
            modifier = modifier,
            placeholder = placeholder,
            enabled = enabled,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            onValueChange = onValueChange,
        )
    }

    @Composable
    override fun switch(
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        MontageSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
        )
    }

    @Composable
    override fun slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        valueRange: ClosedFloatingPointRange<Float>,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        // The platform's own control, where this system's slider is the design language: on iOS 26
        // and newer that is a UIKit slider above the Compose canvas whose knob turns to glass under
        // the finger, and every other platform and system version keeps the Compose track below.
        if (WeftNativeSlider(value, onValueChange, valueRange, modifier, enabled)) return
        MontageSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = modifier,
            enabled = enabled,
        )
    }

    @Composable
    override fun card(
        modifier: Modifier,
        onClick: (() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        val colors = DesignSystemTheme.colors
        val container = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.backgroundElevatedNormal)
        Column(
            modifier = if (onClick == null) {
                container.padding(16.dp)
            } else {
                container.clickable(onClick = onClick).padding(16.dp)
            },
            content = content,
        )
    }

    @Composable
    override fun topBar(
        title: String,
        modifier: Modifier,
        navigationIcon: (@Composable () -> Unit)?,
        actions: @Composable RowScope.() -> Unit,
    ) {
        MontageTopBarRow(
            title = title,
            subtitle = null,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }

    /**
     * The data bar: iOS 26 draws the system's glass material from the items, and every other
     * platform — or a system whose material the façade does not report — draws the same row from
     * the items' icons and labels, so a screen sees one bar either way.
     */
    @Composable
    override fun topBar(
        title: String,
        leading: WeftTopBarItem?,
        actions: List<WeftTopBarItem>,
        subtitle: String?,
        modifier: Modifier,
    ) {
        if (WeftGlassTopBar(title, leading, actions, subtitle, modifier)) return
        val leadingItem = leading
        MontageTopBarRow(
            title = title,
            subtitle = subtitle,
            modifier = modifier,
            navigationIcon = if (leadingItem == null) {
                null
            } else {
                { MontageTopBarItemButton(leadingItem) }
            },
            actions = {
                actions.forEach { item -> MontageTopBarItemButton(item) }
            },
        )
    }

    @Composable
    override fun divider(modifier: Modifier) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DesignSystemTheme.colors.lineNormalNeutral),
        )
    }

    @Composable
    override fun surface(
        modifier: Modifier,
        color: Color,
        shape: Shape?,
        content: @Composable () -> Unit,
    ) {
        val colors = DesignSystemTheme.colors
        Box(
            modifier = modifier
                .clip(shape ?: RoundedCornerShape(16.dp))
                .background(if (color == Color.Unspecified) colors.backgroundNormalNormal else color),
        ) {
            content()
        }
    }
}

/**
 * The Compose row both top-bar paths draw when the platform has no material of its own.
 *
 * The bar sits on the window's top edge and carries the status-bar inset inside its own material,
 * the way the bottom bar carries the gesture-bar inset, so the frame can hand the content the
 * measured height as top padding and a list can scroll behind the bar.
 */
@Composable
private fun MontageTopBarRow(
    title: String,
    subtitle: String?,
    modifier: Modifier,
    navigationIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = DesignSystemTheme.colors
    // The contract rejects a blank subtitle; a leaf that receives one anyway draws a single line
    // rather than a bar that is tall for nothing.
    val line = subtitle?.takeIf { value -> value.isNotBlank() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.backgroundElevatedNormal)
            .windowInsetsPadding(WantedTopAppBarDefaults.windowInsets)
            // A fixed height instead of heightIn(min = …): the slots are measured against a
            // bounded bar, so a child that wants to fill its slot cannot grow the bar.
            .height(montageTopBarHeight(line))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        navigationIcon?.invoke()
        // The title and its subtitle are one accessibility element: a reader hears "Title, subtitle"
        // once instead of a header followed by a stray second label.
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
        ) {
            BasicText(
                text = title,
                style = DesignSystemTheme.typography.title1Bold.copy(color = colors.labelNormal),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (line != null) {
                BasicText(
                    text = line,
                    style = DesignSystemTheme.typography.caption1Regular
                        .copy(color = colors.labelAlternative),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

/**
 * One [WeftTopBarItem] as the Compose row draws it: the item's tinted glyph in a 44 dp hit target,
 * the same target the glass bar gives it, so a bar looks the same on every platform.
 *
 * A control that carries a menu opens it here: on a tap when the control runs no action of its own,
 * and on a long press when it runs one — the shape a system bar button has with a primary action and
 * a menu. The menu is a popup of the bar's own rows, anchored to the control's trailing edge; the iOS
 * glass bar draws its menu with UIKit, and both present the same [WeftMenuItem] values.
 */
@Composable
private fun MontageTopBarItemButton(item: WeftTopBarItem) {
    val colors = DesignSystemTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val menu = item.menu
    Box {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .combinedClickable(
                    enabled = item.enabled,
                    onLongClick = if (menu == null) null else ({ menuOpen = true }),
                    onClick = {
                        val action = item.onClick
                        if (action != null) action() else menuOpen = true
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(item.icon),
                contentDescription = item.contentDescription,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(
                    if (item.enabled) colors.labelNormal else colors.labelDisable,
                ),
            )
        }
        if (menu != null) {
            MontageTopBarMenu(
                menu = menu,
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            )
        }
    }
}

/**
 * The bar's menu: a popup of [WeftMenuItem] rows under the control that opened it.
 *
 * It is a popup rather than a sheet because a menu is the short list that belongs to a control: it
 * points at the control, one row is one line, and choosing a row closes it. The rows carry the same
 * states a system menu draws — the disabled colour, the error colour for a destructive row, and a
 * check beside the current choice.
 */
@Composable
private fun MontageTopBarMenu(
    menu: List<WeftMenuItem>,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
) {
    if (!expanded) return
    val colors = DesignSystemTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Popup(
        alignment = Alignment.TopEnd,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 180.dp, max = 280.dp)
                .shadow(elevation = 12.dp, shape = shape)
                .clip(shape)
                .background(colors.backgroundElevatedNormal)
                .padding(vertical = 6.dp),
        ) {
            menu.forEach { row ->
                val rowColor = when {
                    !row.enabled -> colors.labelDisable
                    row.destructive -> colors.statusNegative
                    else -> colors.labelNormal
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = row.enabled) {
                            onDismissRequest()
                            row.onClick()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.icon?.let { icon ->
                        Image(
                            painter = rememberVectorPainter(icon),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            colorFilter = ColorFilter.tint(rowColor),
                        )
                    }
                    BasicText(
                        text = row.label,
                        modifier = Modifier.weight(1f),
                        style = DesignSystemTheme.typography.body1ReadingRegular.copy(color = rowColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.selected) {
                        BasicText(
                            text = "\u2713",
                            style = DesignSystemTheme.typography.body1ReadingRegular.copy(color = rowColor),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private data class MontageTheme(
    override val isDark: Boolean,
    override val colors: WeftColors,
    override val typography: WeftTypography,
    override val shapes: WeftShapes,
) : WeftTheme {
    override val designSystemId: String = "montage"

    override val spacing: WeftSpacing = WeftSpacing()
}

private fun roleStyle(role: WeftTextRole, typography: MontageTypography): TextStyle = when (role) {
    WeftTextRole.Display -> typography.display1Bold
    WeftTextRole.Headline -> typography.heading1Bold
    WeftTextRole.Title -> typography.title1Bold
    WeftTextRole.Body -> typography.body1ReadingRegular
    WeftTextRole.Label -> typography.label1Medium
    WeftTextRole.Caption -> typography.caption1Regular
    // Tabular figures give every digit the same width, so a changing price keeps its columns.
    WeftTextRole.Amount -> typography.body1ReadingRegular.copy(fontFeatureSettings = "tnum")
}

@Composable
private fun MontageSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
) {
    val colors = DesignSystemTheme.colors
    val trackWidth = 44.dp
    val thumbSize = 22.dp
    val offset by animateDpAsState(if (checked) trackWidth - thumbSize - 2.dp else 2.dp)
    Box(
        modifier = modifier
            .size(width = trackWidth, height = 26.dp)
            .clip(CircleShape)
            .background(
                when {
                    !enabled -> colors.interactionDisable
                    checked -> colors.primaryNormal
                    else -> colors.interactionInactive
                },
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Spacer(
            modifier = Modifier
                .offset(x = offset, y = 2.dp)
                .size(thumbSize)
                .clip(CircleShape)
                .background(if (enabled) colors.staticWhite else colors.labelDisable),
        )
    }
}

/**
 * The Compose segmented control: one soft-filled track with two to five equal segments and a
 * single elevated selected pill.
 *
 * `montage-kmp 0.0.13`'s `WantedSegmentedControlSolid` stretches its knob across the full track
 * width under Compose 1.12, so this leaf draws the Montage segmented control from foundation
 * primitives using `backgroundNormalAlternative` for the track (not the darker
 * `interactionInactive`) and `backgroundElevatedNormal` for the selected segment.
 */
@Composable
private fun MontageSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
) {
    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    val trackShape = RoundedCornerShape(10.dp)
    val segmentShape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(trackShape)
            .background(colors.backgroundNormalAlternative)
            .padding(3.dp)
            .selectableGroup()
            .let { if (enabled) it else it.alpha(0.45f) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, title ->
            val selected = index == selectedIndex
            val contentColor = when {
                !enabled -> colors.labelDisable
                selected -> colors.labelNormal
                else -> colors.labelAlternative
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(segmentShape)
                    .then(
                        if (selected) {
                            Modifier
                                .background(colors.backgroundElevatedNormal)
                                .border(0.5.dp, colors.lineNormalAlternative, segmentShape)
                        } else {
                            Modifier
                        },
                    )
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = title,
                    modifier = Modifier.padding(horizontal = 8.dp),
                    style = typography.label1Medium.copy(color = contentColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The Compose bottom bar: a 56 dp strip with the gesture-bar inset below it and one equal-width
 * tab per destination.
 */
@Composable
private fun MontageBottomBar(
    items: List<WeftNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
) {
    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    // Montage 0.0.13 publishes a bottom app bar's window insets but no bar, so this leaf draws
    // the bar: a 56 dp strip with the gesture-bar inset below it, one equal-width tab per
    // destination, and Modifier.selectable(role = Role.Tab) so the selected tab and its role
    // reach accessibility services. The tab is tinted rather than pilled or indented, because
    // Montage has no bottom-bar tab component whose selected indicator this could reuse.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.backgroundElevatedNormal)
            .windowInsetsPadding(WantedBottomAppBarDefaults.windowInsets)
            .height(MontageBottomBarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            val contentColor = when {
                !item.enabled -> colors.labelDisable
                selected -> colors.primaryNormal
                else -> colors.labelAlternative
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(
                        selected = selected,
                        enabled = item.enabled,
                        role = Role.Tab,
                        onClick = { onSelect(index) },
                    )
                    .semantics {
                        // Compose has no accessibility value: a state description is the only channel
                        // that says something about a tab besides its name and its selection.
                        item.badge?.let { badge -> stateDescription = badge }
                    },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.size(24.dp)) {
                    Image(
                        painter = rememberVectorPainter(item.icon),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        colorFilter = ColorFilter.tint(contentColor),
                    )
                    val badge = item.badge
                    if (badge != null) {
                        MontageNavBadge(
                            text = badge,
                            containerColor = colors.statusNegative,
                            contentColor = colors.staticWhite,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 8.dp, y = (-6).dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                BasicText(
                    text = item.label,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = typography.caption1Regular.copy(color = contentColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The mark a destination's badge draws on its icon: a pill of the leaf's negative colour that grows
 * with its text and keeps a 16 dp floor, so a single digit still reads as a mark rather than a dot.
 * Montage's colour scheme is Wanted's, so the pill takes `statusNegative` on `staticWhite` — the
 * same pair a destructive action uses — rather than a colour this leaf would invent.
 *
 * The pill is decoration for a screen reader: the tab it sits on carries the badge text as its state
 * description, so announcing the pill too would say the count twice.
 */
@Composable
private fun MontageNavBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 16.dp)
            .widthIn(min = 16.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = DesignSystemTheme.typography.caption1Regular.copy(
                color = contentColor,
                fontSize = 11.sp,
                lineHeight = 14.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Draws the progress ring [loadingOverlay] shows.
 *
 * The ring is drawn here rather than taken from Montage's own components so the overlay keeps one look on every
 * target and can stop moving when the app reports reduced motion: an indeterminate ring is a
 * rotation this module owns, so `reduceMotion` simply does not start it.
 */
@Composable
private fun WeftLoadingRing(
    progress: Float?,
    trackColor: Color,
    indicatorColor: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val rotation = if (progress == null && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "weft-loading")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
            ),
            label = "weft-loading-rotation",
        ).value
    } else {
        // A determinate ring does not spin, and a reader who asked for less motion gets the shape
        // it would have had without the rotation.
        0f
    }
    Canvas(
        modifier = modifier
            .size(40.dp)
            .semantics {
                progressBarRangeInfo = if (progress == null) {
                    ProgressBarRangeInfo.Indeterminate
                } else {
                    ProgressBarRangeInfo(progress, 0f..1f)
                }
            },
    ) {
        val strokeWidth = 3.dp.toPx()
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
        val sweep = if (progress == null) 270f else (360f * progress).coerceIn(0f, 360f)
        if (sweep > 0f) {
            drawArc(
                color = indicatorColor,
                startAngle = rotation - 90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
    }
}
