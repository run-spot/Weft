package run.thespot.weft.demo.feature.designsystem

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry
import run.thespot.weft.navigation.WeftNavController

/**
 * Registers the design-system tour with the demo catalog.
 *
 * The concrete class is the Koin primary key and [WeftDemoEntry] is a secondary binding, so each
 * feature can bind the same contract without overwriting another.
 */
@Single(binds = [WeftDemoEntry::class])
public class DesignSystemDemoEntry(
    private val session: DemoSession,
    private val controller: WeftNavController,
) : WeftDemoEntry {
    override val id: String = "design-system"

    override val title: String = "Design systems"

    override val subtitle: String =
        "Install Montage, Material 3 or MIUIX and watch every screen restyle in place."

    override val badge: String = "UI"

    override val order: Int = 10

    @Composable
    override fun Content(onBack: () -> Unit) {
        DesignSystemDemoScreen(session = session, controller = controller, onBack = onBack)
    }
}
