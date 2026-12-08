package run.thespot.weft.designsystem.material3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftHealthCheck
import run.thespot.weft.core.WeftPlugin
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftColors
import run.thespot.weft.core.designsystem.WeftDesignSystem
import run.thespot.weft.core.designsystem.WeftDesignSystemConfig
import run.thespot.weft.core.designsystem.WeftShapes
import run.thespot.weft.core.designsystem.WeftSnackbarData
import run.thespot.weft.core.designsystem.WeftSpacing
import run.thespot.weft.core.designsystem.WeftTextRole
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
 * Material 3 supplies every primitive this adapter needs, so the adapter only maps Weft's semantic
 * tokens and components onto `MaterialTheme`. Only this module may depend on Compose Material 3; an
 * app uses the `Weft*` components from `:weft-core` and never imports `androidx.compose.material3`.
 */
public object Material3DesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class

    override val pluginName: String = "Material3DesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem {
        val config = WeftDesignSystemConfig().apply(block)
        return Material3WeftDesignSystem(config.darkTheme)
    }

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit

    override fun healthCheck(plugin: WeftDesignSystem): List<WeftHealthCheck> = emptyList()
}

private class Material3WeftDesignSystem(
    override val preferredDarkTheme: Boolean?,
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
            title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
            modifier = modifier,
            navigationIcon = { navigationIcon?.invoke() },
            actions = actions,
        )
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
