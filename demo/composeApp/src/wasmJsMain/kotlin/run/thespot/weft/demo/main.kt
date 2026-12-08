package run.thespot.weft.demo

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

/**
 * Browser entry point.
 *
 * `ComposeViewport` attaches the same `WeftDemoApp` the Android activity and the iOS controller show
 * to the `compose-root` element in `wasmJsMain/resources/index.html`. The shell itself is unchanged:
 * Koin still collects `getAll<WeftDemoEntry>()`, so every capability page the native apps list is in
 * the catalog here too, and only the page bodies that need a device capability degrade.
 */
@OptIn(ExperimentalComposeUiApi::class)
public fun main() {
    ComposeViewport(viewportContainerId = "compose-root") {
        WeftDemoApp()
    }
}
