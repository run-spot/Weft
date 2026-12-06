package run.thespot.weft.demo.feature.push

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the push demo with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class PushDemoEntry : WeftDemoEntry {
    override val id: String = "push"

    override val title: String = "Push"

    override val subtitle: String =
        "Read notification permission and post a local notification, with or without a push provider."

    override val badge: String = "PUSH"

    override val order: Int = 62

    @Composable
    override fun Content(onBack: () -> Unit) {
        PushDemoScreen(onBack = onBack)
    }
}
