package run.thespot.weft.designsystem.miuix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixDivider
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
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
 * MIUIX supplies the MIUI-flavoured color scheme, type scale, and every primitive this adapter
 * needs. Only this module may depend on `top.yukonga.miuix.kmp`; an app uses the `Weft*` components
 * from `:weft-core` and never imports MIUIX directly.
 */
public object MiuixDesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class

    override val pluginName: String = "MiuixDesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem {
        val config = WeftDesignSystemConfig().apply(block)
        return MiuixWeftDesignSystem(config.darkTheme)
    }

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit

    override fun healthCheck(plugin: WeftDesignSystem): List<WeftHealthCheck> = emptyList()
}

private class MiuixWeftDesignSystem(
    override val preferredDarkTheme: Boolean?,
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
