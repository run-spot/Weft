package run.thespot.weft.designsystem.material3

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlin.reflect.KClass

/**
 * Compose Multiplatform Material 3 design system for Weft.
 *
 * ```kotlin
 * Weft {
 *     install(Material3DesignSystem)
 * }
 * ```
 *
 * Material 3 supplies almost every primitive this adapter needs, so the adapter mostly maps Weft's
 * semantic tokens and components onto `MaterialTheme`. The exceptions are the row's click, its
 * chevron, and the skeleton: `ListItem` publishes no `onClick`, the dependency policy forbids
 * `material-icons`, and Material 3 has no skeleton, so those three are composed in this module.
 * Only this module may depend on Compose Material 3; an app uses the `Weft*` components from
 * `:weft-core` and never imports `androidx.compose.material3`.
 */
public object Material3DesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class

    override val pluginName: String = "Material3DesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem {
        val config = WeftDesignSystemConfig().apply(block)
        return Material3WeftDesignSystem(config.darkTheme, config.reduceMotion)
    }

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit

    override fun healthCheck(plugin: WeftDesignSystem): List<WeftHealthCheck> = emptyList()
}

private class Material3WeftDesignSystem(
    override val preferredDarkTheme: Boolean?,
    override val reduceMotion: Boolean,
) : WeftDesignSystem {
    override val id: String = "material3"

    override val displayName: String = "Compose Material 3"

    @Composable
    override fun provideTheme(isDarkTheme: Boolean, content: @Composable () -> Unit) {
        MaterialTheme(
            colorScheme = if (isDarkTheme) darkColorScheme() else lightColorScheme(),
            content = content,
        )
    }

    @Composable
    override fun theme(isDarkTheme: Boolean): WeftTheme {
        val colors = MaterialTheme.colorScheme
        val typography = MaterialTheme.typography
        val shapes = MaterialTheme.shapes
        return Material3Theme(
            isDark = isDarkTheme,
            colors = WeftColors(
                primary = colors.primary,
                onPrimary = colors.onPrimary,
                secondary = colors.secondary,
                onSecondary = colors.onSecondary,
                background = colors.background,
                onBackground = colors.onBackground,
                surface = colors.surface,
                onSurface = colors.onSurface,
                surfaceVariant = colors.surfaceVariant,
                onSurfaceVariant = colors.onSurfaceVariant,
                outline = colors.outline,
                error = colors.error,
                onError = colors.onError,
                success = colors.tertiary,
                onSuccess = colors.onTertiary,
                disabledContainer = colors.onSurface.copy(alpha = 0.12f),
                onDisabled = colors.onSurface.copy(alpha = 0.38f),
            ),
            typography = WeftTypography(
                display = typography.displayLarge,
                headline = typography.headlineLarge,
                title = typography.titleLarge,
                body = typography.bodyLarge,
                label = typography.labelLarge,
                caption = typography.bodySmall,
            ),
            shapes = WeftShapes(
                small = shapes.small,
                medium = shapes.medium,
                large = shapes.large,
                pill = CircleShape,
            ),
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun scaffold(
        modifier: Modifier,
        topBar: (@Composable () -> Unit)?,
        bottomBar: (@Composable () -> Unit)?,
        snackbarHost: (@Composable () -> Unit)?,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        Scaffold(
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

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun bottomSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        if (!visible) return
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
        Material3AlertBody(visible, onDismissRequest, title, message, textFields, actions, modifier)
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
        // This leaf has no native action sheet, so every platform sees its own modal bottom sheet with
        // the action sheet's rows in it. `anchor` is the platform's shape hint and has no meaning here:
        // a Compose sheet always comes from the bottom edge.
        bottomSheet(visible = true, onDismissRequest = onDismissRequest, modifier = modifier) {
            Material3ActionSheetRows(title, message, actions, cancelLabel, onDismissRequest)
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
        AlertDialog(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
            text = if (text != null || content != null) {
                {
                    Column {
                        text?.let { Text(text = it) }
                        content?.invoke(this)
                    }
                }
            } else {
                null
            },
            confirmButton = { confirmButton?.invoke() },
            dismissButton = { dismissButton?.invoke() },
        )
    }

    @Composable
    override fun snackbar(
        data: WeftSnackbarData,
        onDismiss: () -> Unit,
        modifier: Modifier,
    ) {
        Snackbar(
            modifier = modifier,
            action = data.actionLabel?.let { label ->
                {
                    TextButton(
                        onClick = {
                            data.action?.invoke()
                            onDismiss()
                        },
                    ) {
                        Text(text = label)
                    }
                }
            },
        ) {
            Text(text = data.message)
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
        Text(
            text = text,
            modifier = modifier,
            // Material 3 resolves an unspecified colour to LocalContentColor, which is black outside a
            // Surface; restate the scheme token so text stays readable in the dark theme.
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onBackground else color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            style = roleStyle(role, MaterialTheme.typography),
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
        // Material 3's Text takes no lineBreak parameter, so the policy rides in the role style's
        // paragraph style.
        Text(
            text = text,
            modifier = modifier,
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onBackground else color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            inlineContent = inlineContent,
            style = roleStyle(role, MaterialTheme.typography).copy(lineBreak = lineBreak),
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
        val colors = MaterialTheme.colorScheme
        val typography = MaterialTheme.typography
        val supportingText = supporting ?: ""
        val supportingSlot: (@Composable () -> Unit)? = if (supporting == null) {
            null
        } else {
            {
                Text(
                    text = supportingText,
                    style = typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val trailingSlot: (@Composable () -> Unit)? = if (trailing == null && !showsChevron) {
            null
        } else {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    trailing?.invoke()
                    if (showsChevron) {
                        if (trailing != null) Spacer(Modifier.size(8.dp))
                        Icon(
                            imageVector = ChevronRightIcon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Column(modifier = modifier) {
            // Material 3's ListItem publishes no onClick, so the click and its indication belong to
            // Modifier.clickable. A static row keeps no click modifier at all, which also keeps the
            // row out of the accessibility tree's tappable entries.
            ListItem(
                headlineContent = {
                    Text(
                        text = headline,
                        style = typography.bodyLarge,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick),
                supportingContent = supportingSlot,
                leadingContent = leading,
                trailingContent = trailingSlot,
            )
            if (divider) HorizontalDivider(color = colors.outlineVariant)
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
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(text = label) },
            modifier = modifier,
            enabled = enabled,
        )
    }

    @Composable
    override fun skeleton(modifier: Modifier) {
        SkeletonRectangle(
            modifier = modifier,
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant,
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
        val colors = MaterialTheme.colorScheme
        val typography = MaterialTheme.typography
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
                    colorFilter = ColorFilter.tint(colors.onSurfaceVariant),
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                text = title,
                style = typography.titleLarge,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            if (body != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = bodyText,
                    style = typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (actionLabel != null) {
                Spacer(Modifier.height(20.dp))
                Button(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
            if (secondaryActionLabel != null) {
                TextButton(onClick = onSecondaryAction) {
                    Text(text = secondaryActionLabel)
                }
            }
        }
    }

    @Composable
    override fun loadingOverlay(progress: Float?, message: String?, modifier: Modifier) {
        val colors = MaterialTheme.colorScheme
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
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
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
        // NavigationBar applies NavigationBarDefaults.windowInsets itself, so the bar sits above
        // the gesture bar without navigationBarsPadding() here. Its items announce their selected
        // and enabled state, and the label is already the item's accessible name, so the icon
        // carries no description of its own.
        NavigationBar(modifier = modifier) {
            items.forEachIndexed { index, item ->
                val badge = item.badge
                NavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    icon = {
                        // Material has a badge for an item's icon, so the mark is the library's own
                        // Badge and inherits its error colour, size floor, and text treatment.
                        if (badge == null) {
                            Icon(imageVector = item.icon, contentDescription = null)
                        } else {
                            BadgedBox(badge = { Badge { Text(text = badge) } }) {
                                Icon(imageVector = item.icon, contentDescription = null)
                            }
                        }
                    },
                    label = {
                        Text(
                            text = item.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.semantics {
                        badge?.let { text -> stateDescription = text }
                    },
                    enabled = item.enabled,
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
        Material3SegmentedControl(options, selectedIndex, onSelect, modifier, enabled)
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
            WeftButtonVariant.Primary -> Button(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
            ) {
                Text(text = text)
            }

            // Material has no glass material for a button, so the request draws the secondary look.
            WeftButtonVariant.Glass,
            WeftButtonVariant.Secondary -> OutlinedButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
            ) {
                Text(text = text)
            }

            WeftButtonVariant.Text -> TextButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
            ) {
                Text(text = text)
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
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            singleLine = singleLine,
            placeholder = if (placeholder.isEmpty()) null else {
                { Text(text = placeholder) }
            },
        )
    }

    @Composable
    override fun switch(
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        val colors = MaterialTheme.colorScheme
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.outline,
                uncheckedTrackColor = colors.surfaceVariant,
            ),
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
        val colors = MaterialTheme.colorScheme
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.surfaceVariant,
            ),
        )
    }

    @Composable
    override fun card(
        modifier: Modifier,
        onClick: (() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        val containerColor = MaterialTheme.colorScheme.surface
        if (onClick == null) {
            Card(
                modifier = modifier,
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = containerColor),
            ) {
                Column(modifier = Modifier.padding(16.dp), content = content)
            }
        } else {
            Card(
                onClick = onClick,
                modifier = modifier,
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = containerColor),
            ) {
                Column(modifier = Modifier.padding(16.dp), content = content)
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun topBar(
        title: String,
        modifier: Modifier,
        navigationIcon: (@Composable () -> Unit)?,
        actions: @Composable RowScope.() -> Unit,
    ) {
        TopAppBar(
            title = { TopBarTitle(title = title, subtitle = null) },
            modifier = modifier,
            navigationIcon = { navigationIcon?.invoke() },
            actions = actions,
        )
    }

    /**
     * Material 3 has no native bar material, so the data bar is the same [TopAppBar] the slot
     * version draws, with each item rendered as an icon button and a subtitle under the title.
     *
     * The bar keeps Material's own height: `TopAppBar` measures its title slot, so the two-line
     * title makes it taller by one caption line rather than by a number this leaf imposes.
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun topBar(
        title: String,
        leading: WeftTopBarItem?,
        actions: List<WeftTopBarItem>,
        subtitle: String?,
        modifier: Modifier,
    ) {
        val leadingItem = leading
        TopAppBar(
            title = { TopBarTitle(title = title, subtitle = subtitle) },
            modifier = modifier,
            navigationIcon = { leadingItem?.let { TopBarItemButton(it) } },
            actions = {
                actions.forEach { item -> TopBarItemButton(item) }
            },
        )
    }

    /**
     * The bar's title, with the subtitle under it when there is one, in Material's own type.
     *
     * The two lines are one accessibility element: a reader hears "Title, subtitle" instead of a header
     * followed by a stray label.
     */
    @Composable
    private fun TopBarTitle(title: String, subtitle: String?) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    @Composable
    override fun divider(modifier: Modifier) {
        HorizontalDivider(
            modifier = modifier,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }

    @Composable
    override fun surface(
        modifier: Modifier,
        color: Color,
        shape: Shape?,
        content: @Composable () -> Unit,
    ) {
        Surface(
            modifier = modifier,
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.surface else color,
            shape = shape ?: MaterialTheme.shapes.medium,
            content = content,
        )
    }
}

/**
 * Material 3's segmented control: one pill built from `Surface` and a `selectableGroup`.
 *
 * Material 3's own `SegmentedButton` is not used because a screen's segments here are short labels
 * over one value, which is the shape this pill draws: the track in `surfaceVariant`, the selected
 * segment in `secondaryContainer`, and every segment a radio-role `selectable` so a screen reader
 * announces the set as a single choice.
 */
@Composable
private fun Material3SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val pill = CircleShape
    Surface(
        modifier = modifier.height(32.dp),
        color = colors.surfaceVariant,
        shape = pill,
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
                    !enabled -> colors.onSurface.copy(alpha = 0.38f)
                    selected -> colors.onSecondaryContainer
                    else -> colors.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(2.dp)
                        .clip(pill)
                        .background(if (selected) colors.secondaryContainer else Color.Transparent)
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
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
 * press when it runs one. The menu is Material 3's `DropdownMenu`, so its surface, elevation, and
 * dismissal are the library's, and the rows keep the contract's states: a disabled row, a
 * destructive row in the error colour, and the current choice with a check glyph — Material 3 draws
 * a leading check only with an icon dependency this leaf does not take.
 */
@Composable
private fun TopBarItemButton(item: WeftTopBarItem) {
    val tint = if (item.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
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
        if (menu != null) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                menu.forEach { row ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (row.selected) "\u2713 ${row.label}" else row.label,
                                color = if (row.destructive) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        },
                        onClick = {
                            menuOpen = false
                            row.onClick()
                        },
                        enabled = row.enabled,
                    )
                }
            }
        }
    }
}

private data class Material3Theme(
    override val isDark: Boolean,
    override val colors: WeftColors,
    override val typography: WeftTypography,
    override val shapes: WeftShapes,
) : WeftTheme {
    override val designSystemId: String = "material3"

    override val spacing: WeftSpacing = WeftSpacing()
}

private fun roleStyle(
    role: WeftTextRole,
    typography: androidx.compose.material3.Typography,
): TextStyle = when (role) {
    WeftTextRole.Display -> typography.displayLarge
    WeftTextRole.Headline -> typography.headlineLarge
    WeftTextRole.Title -> typography.titleLarge
    WeftTextRole.Body -> typography.bodyLarge
    WeftTextRole.Label -> typography.labelLarge
    WeftTextRole.Caption -> typography.bodySmall
    // Tabular figures give every digit the same width, so a changing price keeps its columns.
    WeftTextRole.Amount -> typography.bodyLarge.copy(fontFeatureSettings = "tnum")
}

/**
 * The chevron a row shows when it opens another route.
 *
 * Material 3 ships icons through `material-icons`, which the dependency policy forbids, so the
 * shape is built from a vector path here. It is private: Weft has no icon API yet, and a row marker
 * is not one.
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
 * Draws the animated placeholder a skeleton needs, which Material 3 does not publish.
 *
 * The pulse is an alpha animation instead of Montage's gradient shimmer. Compose publishes no
 * portable reduced-motion signal, so the app reports the setting through
 * `WeftDesignSystemConfig.reduceMotion`; with it on, the placeholder keeps its shape and colour at
 * a fixed alpha instead of pulsing.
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
private fun Material3ActionSheetRows(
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
        ActionSheetRow(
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
    ActionSheetRow(
        label = cancelLabel,
        enabled = true,
        color = colors.primary,
        textStyle = typography.label,
        onClick = onDismissRequest,
    )
}

@Composable
private fun ActionSheetRow(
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
 * The ring is drawn here rather than taken from Material 3's own components so the overlay keeps one look on every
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
