package run.thespot.weft.demo.feature.webview

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the web-view tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class WebViewDemoEntry(
    private val session: DemoSession,
) : WeftDemoEntry {
    override val id: String = "webview"

    override val title: String = "Web view"

    override val subtitle: String =
        "Load google.com in the platform engine, drive history, and evaluate JavaScript."

    override val badge: String = "WEB"

    override val order: Int = 20

    @Composable
    override fun Content(onBack: () -> Unit) {
        WebViewDemoScreen(session = session, onBack = onBack)
    }
}
