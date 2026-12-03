package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import run.thespot.weft.core.DuplicateWeftPluginException
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.WeftPlugin
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Behavior of the design-system capability: one implementation per runtime, and every `Weft*`
 * component delegates to the installed implementation.
 *
 * The tests drive a headless composition instead of a UI toolkit, so they run on every target
 * without Montage, Material, or a display.
 */
class WeftDesignSystemTest {
    @Test
    fun installingTwoDesignSystemsFails() {
        val thrown = assertFailsWith<DuplicateWeftPluginException> {
            Weft {
                install(FirstDesignSystem) { darkTheme = false }
                install(SecondDesignSystem) { darkTheme = true }
            }
        }

        assertEquals(WeftDesignSystem::class, thrown.type)
        assertEquals("FirstDesignSystem", thrown.existingPluginName)
        assertEquals("SecondDesignSystem", thrown.newPluginName)
        assertTrue(thrown.message.orEmpty().contains("only one plugin per plugin type", ignoreCase = true))
    }

    @Test
    fun weftAppProvidesTheInstalledDesignSystemTheme() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = true } }

        var observedId: String? = null
        var observedDark: Boolean? = null
        var observedPrimary: Color? = null
        compose {
            WeftApp(weft) {
                val theme = LocalWeftTheme.current
                observedId = theme.designSystemId
                observedDark = theme.isDark
                observedPrimary = theme.colors.primary
            }
        }

        assertEquals("first", observedId)
        assertEquals(true, observedDark)
        assertEquals(Color.Red, observedPrimary)
    }

    @Test
    fun weftComponentsDelegateToTheInstalledDesignSystem() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.calls = 0

        var textCalls = 0
        compose {
            WeftApp(weft) {
                WeftText(text = "hello", role = WeftTextRole.Headline)
                textCalls = textSink.calls
            }
        }

        assertEquals(1, textCalls)
        assertEquals("hello", textSink.lastText)
        assertEquals(WeftTextRole.Headline, textSink.lastRole)
    }

    @Test
    fun themeProviderHonoursTheConfiguredPreference() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        var observedDark: Boolean? = null
        compose {
            WeftApp(weft) {
                observedDark = LocalWeftTheme.current.isDark
            }
        }

        assertEquals(false, observedDark)

        var explicitDark: Boolean? = null
        compose {
            WeftApp(weft) {
                WeftThemeProvider(isDarkTheme = true) {
                    explicitDark = LocalWeftTheme.current.isDark
                }
            }
        }

        assertEquals(true, explicitDark)
    }

    @Test
    fun weftScaffoldDelegatesAndPassesInnerPadding() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        var topPadding: Dp? = null
        var topBarCalls = 0

        compose {
            WeftApp(weft) {
                // A headless composition has no platform configuration, so the caller supplies
                // explicit insets; the default WindowInsets.safeDrawing is a platform value.
                WeftScaffold(
                    topBar = { topBarCalls += 1 },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { padding ->
                    topPadding = padding.calculateTopPadding()
                }
            }
        }

        assertEquals(8.dp, topPadding)
        assertEquals(1, topBarCalls)
    }

    @Test
    fun readingTheThemeWithoutAProviderFails() {
        val thrown = assertFailsWith<IllegalStateException> {
            compose {
                LocalWeftTheme.current
            }
        }

        assertTrue(thrown.message.orEmpty().contains("Weft theme is not provided"))
    }

    @Test
    fun oneDesignSystemResolvesThroughTheRegistry() {
        val weft = Weft { install(FirstDesignSystem) {} }

        assertEquals("first", weft.get<WeftDesignSystem>().id)
    }
}

private object FirstDesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class
    override val pluginName: String = "FirstDesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem =
        FakeDesignSystem(id = "first", config = WeftDesignSystemConfig().apply(block))

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit
}

private object SecondDesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class
    override val pluginName: String = "SecondDesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem =
        FakeDesignSystem(id = "second", config = WeftDesignSystemConfig().apply(block))

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit
}

/** Shared recorder so the composition can assert which implementation received the call. */
private class RecordingTextSink {
    var calls: Int = 0
    var lastText: String? = null
    var lastRole: WeftTextRole? = null
}

private val textSink: RecordingTextSink = RecordingTextSink()

private class FakeDesignSystem(
    override val id: String,
    config: WeftDesignSystemConfig,
) : WeftDesignSystem {
    override val displayName: String = id
    override val preferredDarkTheme: Boolean? = config.darkTheme

    @Composable
    override fun provideTheme(isDarkTheme: Boolean, content: @Composable () -> Unit) {
        content()
    }

    @Composable
    override fun theme(isDarkTheme: Boolean): WeftTheme = FakeTheme(id, isDarkTheme)

    @Composable
    override fun scaffold(
        modifier: Modifier,
        topBar: (@Composable () -> Unit)?,
        bottomBar: (@Composable () -> Unit)?,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        topBar?.invoke()
        content(PaddingValues(8.dp))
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
        textSink.calls += 1
        textSink.lastText = text
        textSink.lastRole = role
    }

    @Composable
    override fun button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    ): Unit = Unit

    @Composable
    override fun textField(
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier,
        placeholder: String,
        enabled: Boolean,
        singleLine: Boolean,
    ): Unit = Unit

    @Composable
    override fun switch(
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ): Unit = Unit

    @Composable
    override fun card(
        modifier: Modifier,
        onClick: (() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit,
    ): Unit = Unit

    @Composable
    override fun topBar(
        title: String,
        modifier: Modifier,
        navigationIcon: (@Composable () -> Unit)?,
        actions: @Composable RowScope.() -> Unit,
    ): Unit = Unit

    @Composable
    override fun divider(modifier: Modifier): Unit = Unit

    @Composable
    override fun surface(
        modifier: Modifier,
        color: Color,
        shape: Shape?,
        content: @Composable () -> Unit,
    ): Unit = Unit
}

private class FakeTheme(
    override val designSystemId: String,
    override val isDark: Boolean,
) : WeftTheme {
    override val colors: WeftColors = WeftColors(
        primary = Color.Red,
        onPrimary = Color.White,
        secondary = Color.Blue,
        onSecondary = Color.White,
        background = Color.White,
        onBackground = Color.Black,
        surface = Color.White,
        onSurface = Color.Black,
        surfaceVariant = Color.LightGray,
        onSurfaceVariant = Color.DarkGray,
        outline = Color.Gray,
        error = Color.Red,
        onError = Color.White,
        success = Color.Green,
        onSuccess = Color.White,
        disabledContainer = Color.LightGray,
        onDisabled = Color.Gray,
    )

    override val typography: WeftTypography = WeftTypography(
        display = TextStyle.Default,
        headline = TextStyle.Default,
        title = TextStyle.Default,
        body = TextStyle.Default,
        label = TextStyle.Default,
        caption = TextStyle.Default,
    )

    override val spacing: WeftSpacing = WeftSpacing()

    override val shapes: WeftShapes = WeftShapes(
        small = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        pill = androidx.compose.foundation.shape.CircleShape,
    )
}

/** Runs [content] in a headless composition and disposes it immediately. */
private fun compose(content: @Composable () -> Unit) {
    val recomposer = Recomposer(EmptyCoroutineContext)
    try {
        val composition = Composition(NoOpApplier, recomposer)
        composition.setContent(content)
        composition.dispose()
    } finally {
        recomposer.cancel()
    }
}

/** Discards every change: the tests assert on captured values, not on a rendered tree. */
private object NoOpApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit

    override fun insertBottomUp(index: Int, instance: Unit) = Unit

    override fun remove(index: Int, count: Int) = Unit

    override fun move(from: Int, to: Int, count: Int) = Unit

    override fun onClear() = Unit
}
