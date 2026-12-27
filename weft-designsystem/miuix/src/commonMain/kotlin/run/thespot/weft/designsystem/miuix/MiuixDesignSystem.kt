package run.thespot.weft.designsystem.miuix

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftHealthCheck
import run.thespot.weft.core.WeftPlugin
import run.thespot.weft.core.designsystem.LocalWeftTheme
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
import top.yukonga.miuix.kmp.basic.Badge as MiuixBadge
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixDivider
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import kotlin.reflect.KClass

/**
 * MIUIX design system for Weft.
 *
 * ```kotlin
 * Weft {
 *     install(MiuixDesignSystem)
 * }
 * ```
 *
 * MIUIX supplies the MIUI-flavoured color scheme, type scale, and most primitives this adapter
 * needs. It publishes no chip, no skeleton, and no empty-state view, so those three are composed in
 * this module from its surface, text, button, and divider. Only this module may depend on
 * `top.yukonga.miuix.kmp`; an app uses the `Weft*` components from `:weft-core` and never imports
 * MIUIX directly.
 */
public object MiuixDesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class

    override val pluginName: String = "MiuixDesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem {
        val config = WeftDesignSystemConfig().apply(block)
        return MiuixWeftDesignSystem(config.darkTheme, config.reduceMotion)
    }

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit

    override fun healthCheck(plugin: WeftDesignSystem): List<WeftHealthCheck> = emptyList()
}

private class MiuixWeftDesignSystem(
    override val preferredDarkTheme: Boolean?,
    override val reduceMotion: Boolean,
) : WeftDesignSystem {
    override val id: String = "miuix"

    override val displayName: String = "MIUIX"

    @Composable
    override fun provideTheme(isDarkTheme: Boolean, content: @Composable () -> Unit) {
        val controller = remember(isDarkTheme) {
            ThemeController(
                colorSchemeMode = if (isDarkTheme) ColorSchemeMode.Dark else ColorSchemeMode.Light,
            )
        }
        MiuixTheme(controller = controller, content = content)
    }

    @Composable
    override fun theme(isDarkTheme: Boolean): WeftTheme {
        val colors = MiuixTheme.colorScheme
        val textStyles = MiuixTheme.textStyles
        return MiuixThemeTokens(
            isDark = isDarkTheme,
            colors = WeftColors(
                primary = colors.primary,
                onPrimary = colors.onPrimary,
                // MIUIX's `secondary` is a neutral button/container fill (#E6E6E6 light, #505050
                // dark), so it is not an accent a foreground can be drawn with. The accent that
                // stays readable on both its surfaces is the content colour of its emphasis
                // container, which is what Weft's secondary tint (secondary at 12% behind
                // secondary-coloured text) needs.
                secondary = colors.onTertiaryContainer,
                onSecondary = colors.onPrimary,
                background = colors.background,
                onBackground = colors.onBackground,
                surface = colors.surface,
                onSurface = colors.onSurface,
                surfaceVariant = colors.surfaceContainer,
                onSurfaceVariant = colors.onSurfaceContainer,
                outline = colors.dividerLine,
                error = colors.error,
                onError = colors.onError,
                // MIUIX has no positive/status token: its tertiary container is a blue-tinted
                // container, not a success colour. Each mode gets a green with a contrast ratio of
                // at least 4.5:1 against its own background, so a success pill stays legible as a
                // 12%-tinted fill and as text.
                success = if (isDarkTheme) SuccessDark else SuccessLight,
                onSuccess = if (isDarkTheme) OnSuccessDark else OnSuccessLight,
                disabledContainer = colors.disabledSecondaryVariant,
                onDisabled = colors.disabledOnSurface,
            ),
            typography = WeftTypography(
                display = textStyles.title1,
                headline = textStyles.title2,
                title = textStyles.title3,
                body = textStyles.main,
                label = textStyles.button,
                caption = textStyles.footnote1,
            ),
            shapes = WeftShapes(
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(24.dp),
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
        // MIUIX Scaffold hosts its overlay/popup layer, so a screen that uses a Miuix dialog or
        // popup must be inside this call.
        MiuixScaffold(
            modifier = modifier,
            topBar = { topBar?.invoke() },
            bottomBar = { bottomBar?.invoke() },
            snackbarHost = {
                Box(modifier = Modifier.navigationBarsPadding().imePadding()) {
                    snackbarHost?.invoke()
                }
            },
            contentWindowInsets = contentWindowInsets,
            content = content,
        )
    }

    @Composable
    override fun bottomSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        OverlayBottomSheet(
            show = visible,
            modifier = modifier,
            onDismissRequest = onDismissRequest,
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                content()
            }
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
        MiuixAlertBody(visible, onDismissRequest, title, message, textFields, actions, modifier)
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
        if (!visible) return
        // This leaf has no native action sheet, so every platform sees its own overlay bottom sheet
        // with the action sheet's rows in it. `anchor` is the platform's shape hint and has no meaning
        // here: an overlay sheet always comes from the bottom edge.
        bottomSheet(visible = true, onDismissRequest = onDismissRequest, modifier = modifier) {
            MiuixActionSheetRows(title, message, actions, cancelLabel, onDismissRequest)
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
        OverlayDialog(
            show = visible,
            modifier = modifier,
            title = title,
            summary = text,
            onDismissRequest = onDismissRequest,
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                content?.invoke(this)
                if (confirmButton != null || dismissButton != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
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
        MiuixSurface(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MiuixTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixText(
                    text = data.message,
                    modifier = Modifier.weight(1f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.main,
                )
                data.actionLabel?.let { label ->
                    Spacer(Modifier.width(12.dp))
                    MiuixTextButton(
                        text = label,
                        onClick = {
                            data.action?.invoke()
                            onDismiss()
                        },
                    )
                }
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
        MiuixText(
            text = text,
            modifier = modifier,
            // MIUIX resolves an unspecified colour outside its own components to the platform default;
            // restate the scheme token so text stays readable in the dark theme.
            color = if (color == Color.Unspecified) MiuixTheme.colorScheme.onBackground else color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            style = roleStyle(role, MiuixTheme.textStyles),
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
        // MIUIX Text takes no lineBreak parameter, so the policy rides in the role style's
        // paragraph style.
        MiuixText(
            text = text,
            modifier = modifier,
            color = if (color == Color.Unspecified) MiuixTheme.colorScheme.onBackground else color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            inlineContent = inlineContent,
            style = roleStyle(role, MiuixTheme.textStyles).copy(lineBreak = lineBreak),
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
        val colors = MiuixTheme.colorScheme
        val endActionsSlot: (@Composable RowScope.() -> Unit)? =
            if (trailing == null && !showsChevron) {
                null
            } else {
                {
                    trailing?.invoke()
                    if (showsChevron) {
                        if (trailing != null) Spacer(Modifier.width(8.dp))
                        MiuixIcon(
                            imageVector = ChevronRightIcon,
                            contentDescription = null,
                            tint = colors.onSurfaceContainer,
                        )
                    }
                }
            }
        Column(modifier = modifier) {
            // BasicComponent is MIUIX's row: a title, a summary, a start action, end actions, and a
            // click that stays null on a static row. It publishes no chevron and no separator, so
            // both are added here from the leaf's own vector and divider.
            MiuixBasicComponent(
                title = headline,
                summary = supporting,
                startAction = leading,
                endActions = endActionsSlot,
                onClick = onClick,
            )
            if (divider) MiuixDivider()
        }
    }

    @Composable
    override fun chip(
        label: String,
        selected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        val colors = MiuixTheme.colorScheme
        // MIUIX 0.9.4 publishes no chip, so this leaf composes one: a pill surface, the button text
        // style, and Modifier.selectable, which supplies the accessibility state that a chip's
        // selection needs. Its press ripple is therefore a selection indication, not MIUIX's own.
        val containerColor = when {
            !enabled -> colors.disabledSecondaryVariant
            selected -> colors.primary
            else -> colors.surfaceContainer
        }
        val contentColor = when {
            !enabled -> colors.disabledOnSurface
            selected -> colors.onPrimary
            else -> colors.onSurfaceContainer
        }
        MiuixSurface(
            modifier = modifier,
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
        ) {
            Row(
                modifier = Modifier
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.Checkbox,
                        onClick = onClick,
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixText(
                    text = label,
                    style = MiuixTheme.textStyles.button,
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
    }

    @Composable
    override fun skeleton(modifier: Modifier) {
        SkeletonRectangle(
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
            color = MiuixTheme.colorScheme.surfaceContainer,
            motionEnabled = !reduceMotion,
        )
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
        stateView(
            title = title,
            body = body,
            icon = null,
            actionLabel = actionLabel,
            onAction = onAction,
            secondaryActionLabel = secondaryActionLabel,
            onSecondaryAction = onSecondaryAction,
            modifier = modifier,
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
        val colors = MiuixTheme.colorScheme
        val textStyles = MiuixTheme.textStyles
        val bodyText = body ?: ""
        Column(
            modifier = modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                Image(
                    painter = rememberVectorPainter(icon),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    colorFilter = ColorFilter.tint(colors.onSurfaceContainer),
                )
                Spacer(Modifier.height(12.dp))
            }
            MiuixText(
                text = title,
                style = textStyles.title3,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            if (body != null) {
                Spacer(Modifier.height(8.dp))
                MiuixText(
                    text = bodyText,
                    style = textStyles.main,
                    color = colors.onSurfaceContainer,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (actionLabel != null) {
                Spacer(Modifier.height(20.dp))
                MiuixButton(
                    onClick = onAction,
                    colors = MiuixButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(text = actionLabel, style = textStyles.button)
                }
            }
            if (secondaryActionLabel != null) {
                MiuixTextButton(text = secondaryActionLabel, onClick = onSecondaryAction)
            }
        }
    }

    @Composable
    override fun loadingOverlay(progress: Float?, message: String?, modifier: Modifier) {
        val colors = MiuixTheme.colorScheme
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.background.copy(alpha = WeftStateTiming.OverlayScrimAlpha)),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WeftLoadingRing(
                    progress = progress,
                    trackColor = colors.outline,
                    indicatorColor = colors.primary,
                    reduceMotion = reduceMotion,
                )
                if (message != null) {
                    Spacer(Modifier.height(12.dp))
                    MiuixText(
                        text = message,
                        style = MiuixTheme.textStyles.main,
                        color = colors.onBackground,
                        textAlign = TextAlign.Center,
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
        // MIUIX's NavigationBar is the native bar: it draws the divider, keeps the caption-bar and
        // gesture-bar insets itself (defaultWindowInsetsPadding), and its item takes the icon and
        // label as values. Its own selected tint and press feedback therefore apply unchanged.
        MiuixNavigationBar(modifier = modifier) {
            items.forEachIndexed { index, item ->
                val badge = item.badge
                MiuixNavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    icon = item.icon,
                    label = item.label,
                    enabled = item.enabled,
                    // MIUIX anchors a badge slot to the item's icon, so the mark is its own Badge
                    // instead of a pill this leaf would have to place.
                    badge = if (badge == null) {
                        null
                    } else {
                        { MiuixBadge { MiuixText(text = badge, style = MiuixTheme.textStyles.footnote1) } }
                    },
                    modifier = Modifier.semantics {
                        badge?.let { text -> stateDescription = text }
                    },
                )
            }
        }
    }

    @Composable
    override fun segmentedControl(
        options: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        MiuixSegmentedControl(options, selectedIndex, onSelect, modifier, enabled)
    }

    @Composable
    override fun iconButton(
        icon: ImageVector,
        contentDescription: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    ) {
        run.thespot.weft.core.designsystem.WeftIconButtonDefaults.Content(
            icon, contentDescription, onClick, modifier, enabled, variant,
        )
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
            WeftButtonVariant.Primary -> MiuixButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                colors = MiuixButtonDefaults.buttonColorsPrimary(),
            ) {
                MiuixText(text = text, style = MiuixTheme.textStyles.button)
            }

            // Miuix has no glass material for a button, so the request draws the secondary look.
            WeftButtonVariant.Glass,
            WeftButtonVariant.Secondary -> MiuixButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
            ) {
                MiuixText(text = text, style = MiuixTheme.textStyles.button)
            }

            WeftButtonVariant.Text -> MiuixTextButton(
                text = text,
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
            )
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
        MiuixTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = placeholder,
            useLabelAsPlaceholder = true,
            enabled = enabled,
            singleLine = singleLine,
        )
    }

    @Composable
    override fun switch(
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        MiuixSwitch(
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
        // Miuix publishes its own slider, so the leaf keeps its library's shape: the value, the
        // callback, the height and the range are the whole contract, and Miuix draws the rest.
        MiuixSlider(value, onValueChange, modifier, enabled, valueRange)
    }

    @Composable
    override fun card(
        modifier: Modifier,
        onClick: (() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        // MiuixCard defaults to insideMargin = PaddingValues(0.dp) and clips to its 16.dp corners,
        // so content has to bring its own inset - the same 16.dp that Material 3 and Montage apply.
        if (onClick == null) {
            MiuixCard(modifier = modifier) {
                Column(modifier = Modifier.padding(CardContentPadding), content = content)
            }
        } else {
            MiuixCard(modifier = modifier, onClick = onClick) {
                Column(modifier = Modifier.padding(CardContentPadding), content = content)
            }
        }
    }

    @Composable
    override fun topBar(
        title: String,
        modifier: Modifier,
        navigationIcon: (@Composable () -> Unit)?,
        actions: @Composable RowScope.() -> Unit,
    ) {
        MiuixTopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = { navigationIcon?.invoke() },
            actions = actions,
        )
    }

    /**
     * Miuix has no native bar material, so the data bar is the same [MiuixTopAppBar] the slot
     * version draws, with each item rendered as an icon button.
     *
     * Miuix's own bar takes a `subtitle`, so the second line is the leaf's: it is drawn under the
     * title in Miuix's supporting colour, at Miuix's caption size, and the bar keeps its own height.
     * An empty subtitle is Miuix's "no subtitle", which is why the contract rejects a blank one.
     */
    @Composable
    override fun topBar(
        title: String,
        leading: WeftTopBarItem?,
        actions: List<WeftTopBarItem>,
        subtitle: String?,
        modifier: Modifier,
    ) {
        val leadingItem = leading
        MiuixTopAppBar(
            title = title,
            subtitle = subtitle.orEmpty(),
            modifier = modifier,
            navigationIcon = { leadingItem?.let { TopBarItemButton(it) } },
            actions = {
                actions.forEach { item -> TopBarItemButton(item) }
            },
        )
    }

    @Composable
    override fun divider(modifier: Modifier) {
        MiuixDivider(modifier = modifier)
    }

    @Composable
    override fun surface(
        modifier: Modifier,
        color: Color,
        shape: Shape?,
        content: @Composable () -> Unit,
    ) {
        MiuixSurface(
            modifier = modifier,
            shape = shape ?: RoundedCornerShape(16.dp),
            color = if (color == Color.Unspecified) MiuixTheme.colorScheme.surface else color,
            content = content,
        )
    }
}

/**
 * MIUIX's segmented control: one pill from `MiuixSurface` and a `selectableGroup`.
 *
 * MIUIX has no segmented control of its own, so the shape is the one its surfaces draw: the track in
 * the container colour, the selected segment in the high surface every MIUIX card and bar uses, and
 * every segment a radio-role `selectable` so a screen reader announces the set as one choice.
 */
@Composable
private fun MiuixSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
) {
    val colors = MiuixTheme.colorScheme
    val pill = CircleShape
    MiuixSurface(
        modifier = modifier.height(32.dp),
        shape = pill,
        color = colors.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, title ->
                val selected = index == selectedIndex
                val contentColor = when {
                    !enabled -> colors.disabledOnSurface
                    selected -> colors.onSurfaceContainer
                    else -> colors.onSurfaceContainer.copy(alpha = 0.7f)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(2.dp)
                        .clip(pill)
                        .background(if (selected) colors.surfaceContainerHigh else Color.Transparent)
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixText(
                        text = title,
                        style = MiuixTheme.textStyles.button,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * One [WeftTopBarItem] as this design system's row draws it: the item's tinted glyph in a 44 dp hit
 * target, the same target the native bar gives it, so the bar keeps one set of sizes everywhere.
 *
 * A control that carries a menu opens it on a tap when it runs no action of its own, and on a long
 * press when it runs one. The menu is a popup of this leaf's own surface and text — MIUIX publishes no
 * menu component, and a popup in the bar keeps the rows under the control that opened them.
 */
@Composable
private fun TopBarItemButton(item: WeftTopBarItem) {
    val tint = if (item.enabled) {
        MiuixTheme.colorScheme.onBackground
    } else {
        MiuixTheme.colorScheme.onBackground.copy(alpha = 0.38f)
    }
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
                colorFilter = ColorFilter.tint(tint),
            )
        }
        if (menu != null && menuOpen) {
            val shape = RoundedCornerShape(12.dp)
            Popup(
                alignment = Alignment.TopEnd,
                onDismissRequest = { menuOpen = false },
                properties = PopupProperties(focusable = true),
            ) {
                Box(modifier = Modifier.shadow(elevation = 12.dp, shape = shape)) {
                    MiuixSurface(
                        modifier = Modifier,
                        shape = shape,
                        color = MiuixTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(min = 180.dp, max = 280.dp)
                                .padding(vertical = 6.dp),
                        ) {
                            menu.forEach { row ->
                                val rowColor = when {
                                    !row.enabled -> MiuixTheme.colorScheme.onBackground.copy(alpha = 0.38f)
                                    row.destructive -> MiuixTheme.colorScheme.error
                                    else -> MiuixTheme.colorScheme.onBackground
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = row.enabled) {
                                            menuOpen = false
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
                                    MiuixText(
                                        text = row.label,
                                        modifier = Modifier.weight(1f),
                                        color = rowColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MiuixTheme.textStyles.main,
                                    )
                                    if (row.selected) {
                                        MiuixText(
                                            text = "\u2713",
                                            color = rowColor,
                                            maxLines = 1,
                                            style = MiuixTheme.textStyles.main,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val CardContentPadding = 16.dp

/** Success accent for the light scheme; 5.4:1 on MIUIX's light surface. */
private val SuccessLight = Color(0xFF1E7A3C)

/** Content drawn on [SuccessLight]. */
private val OnSuccessLight = Color.White

/** Success accent for the dark scheme; 6.9:1 on MIUIX's dark surface. */
private val SuccessDark = Color(0xFF4CC26A)

/** Content drawn on [SuccessDark]. */
private val OnSuccessDark = Color(0xFF0A0A0A)

private data class MiuixThemeTokens(
    override val isDark: Boolean,
    override val colors: WeftColors,
    override val typography: WeftTypography,
    override val shapes: WeftShapes,
) : WeftTheme {
    override val designSystemId: String = "miuix"

    override val spacing: WeftSpacing = WeftSpacing()
}

private fun roleStyle(
    role: WeftTextRole,
    textStyles: top.yukonga.miuix.kmp.theme.TextStyles,
): TextStyle = when (role) {
    WeftTextRole.Display -> textStyles.title1
    WeftTextRole.Headline -> textStyles.title2
    WeftTextRole.Title -> textStyles.title3
    WeftTextRole.Body -> textStyles.main
    WeftTextRole.Label -> textStyles.button
    WeftTextRole.Caption -> textStyles.footnote1
    // Tabular figures give every digit the same width, so a changing price keeps its columns.
    WeftTextRole.Amount -> textStyles.main.copy(fontFeatureSettings = "tnum")
}

/**
 * The chevron a row shows when it opens another route.
 *
 * MIUIX publishes no chevron for its rows and the dependency policy forbids `material-icons`, so
 * the shape is built from a vector path here. It is private: Weft has no icon API yet, and a row
 * marker is not one.
 */
private val ChevronRightIcon: ImageVector = ImageVector.Builder(
    name = "weft.chevronRight",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(9f, 6f)
        lineTo(11f, 6f)
        lineTo(17f, 12f)
        lineTo(11f, 18f)
        lineTo(9f, 18f)
        lineTo(15f, 12f)
        close()
    }
}.build()

/**
 * Draws the animated placeholder a skeleton needs, which MIUIX does not publish.
 *
 * The pulse is an alpha animation. Compose publishes no portable reduced-motion signal, so the app
 * reports the setting through `WeftDesignSystemConfig.reduceMotion`; with it on, the placeholder
 * keeps its shape and colour at a fixed alpha instead of pulsing.
 */
@Composable
private fun SkeletonRectangle(
    modifier: Modifier,
    shape: Shape,
    color: Color,
    motionEnabled: Boolean,
) {
    if (!motionEnabled) {
        Box(modifier = modifier.clip(shape).background(color.copy(alpha = 0.35f)))
        return
    }
    val transition = rememberInfiniteTransition(label = "weft-skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "weft-skeleton-alpha",
    )
    Box(modifier = modifier.clip(shape).background(color.copy(alpha = alpha)))
}

/**
 * The rows of the Compose action sheet: an optional title and message, the actions in order, a
 * divider, and the cancel row last.
 *
 * The rows read the semantic tokens of the installed design system, so they keep this leaf's
 * typography and colours while saying the same thing the native sheet says. 52 dp is the system
 * action sheet's row height, so the fallback does not look lighter than the sheet it stands in for.
 */
@Composable
private fun MiuixActionSheetRows(
    title: String?,
    message: String?,
    actions: List<WeftActionSheetItem>,
    cancelLabel: String,
    onDismissRequest: () -> Unit,
) {
    val colors = LocalWeftTheme.current.colors
    val typography = LocalWeftTheme.current.typography
    if (title != null) {
        BasicText(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            style = typography.title.copy(color = colors.onSurface),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (message != null) {
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = message,
            modifier = Modifier.fillMaxWidth(),
            style = typography.caption.copy(color = colors.onSurfaceVariant),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(8.dp))
    actions.forEach { item ->
        MiuixActionSheetRow(
            label = item.label,
            enabled = item.enabled,
            color = when {
                !item.enabled -> colors.onDisabled
                item.destructive -> colors.error
                else -> colors.onSurface
            },
            textStyle = typography.body,
            onClick = item.onClick,
        )
    }
    Spacer(Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.outline),
    )
    // The cancel row reports the dismissal rather than choosing anything: it is the same outcome as
    // tapping outside the sheet, and a screen closes the sheet from `onDismissRequest`.
    MiuixActionSheetRow(
        label = cancelLabel,
        enabled = true,
        color = colors.primary,
        textStyle = typography.label,
        onClick = onDismissRequest,
    )
}

@Composable
private fun MiuixActionSheetRow(
    label: String,
    enabled: Boolean,
    color: Color,
    textStyle: TextStyle,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = label,
            style = textStyle.copy(color = color),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Draws the progress ring [loadingOverlay] shows.
 *
 * The ring is drawn here rather than taken from MIUIX's own components so the overlay keeps one look on every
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
