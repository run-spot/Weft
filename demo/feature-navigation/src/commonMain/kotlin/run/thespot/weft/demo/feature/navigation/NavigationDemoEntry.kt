package run.thespot.weft.demo.feature.navigation

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.WeftDemoEntry
import run.thespot.weft.navigation.WeftNavController

/** Registers the navigation tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class NavigationDemoEntry(
    private val controller: WeftNavController,
) : WeftDemoEntry {
    override val id: String = "navigation"

    override val title: String = "Navigation"

    override val subtitle: String =
        "Navigation 3 through weft-navigation: push, pop and read the back stack depth."

    override val badge: String = "NAV"

    override val order: Int = 40

    @Composable
    override fun Content(onBack: () -> Unit) {
        NavigationDemoScreen(controller = controller, onBack = onBack)
    }
}
