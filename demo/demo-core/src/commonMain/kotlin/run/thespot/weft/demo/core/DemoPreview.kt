package run.thespot.weft.demo.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp

/**
 * Wraps demo content in a runtime with the default design system installed, for `@Preview`.
 *
 * A preview has no Koin graph and no device capabilities, so it renders the screen against a
 * minimal runtime: the components, tokens, and scaffold resolve and platform surfaces such as the
 * WebView and the map fall back to their own preview placeholders.
 */
@Composable
public fun DemoPreview(content: @Composable () -> Unit) {
    val weft = remember {
        Weft {
            install(DemoDesignSystem.Montage.plugin)
        }
    }
    WeftApp(weft, content)
}
