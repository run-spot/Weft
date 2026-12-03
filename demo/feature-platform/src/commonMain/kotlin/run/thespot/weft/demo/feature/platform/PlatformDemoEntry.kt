package run.thespot.weft.demo.feature.platform

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the platform-capability tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class PlatformDemoEntry(
    private val session: DemoSession,
) : WeftDemoEntry {
    override val id: String = "platform"

    override val title: String = "Platform capabilities"

    override val subtitle: String =
        "Login, push, live activity and the Unity game engine: contract status and what each one needs."

    override val badge: String = "PLATFORM"

    override val order: Int = 60

    @Composable
    override fun Content(onBack: () -> Unit) {
        PlatformDemoScreen(session = session, onBack = onBack)
    }
}
