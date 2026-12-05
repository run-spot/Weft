package run.thespot.weft.demo.feature.gamebevy

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry
import run.thespot.weft.navigation.WeftNavController

/**
 * Registers the Bevy tour with the demo catalog.
 *
 * The concrete class is the Koin primary key and [WeftDemoEntry] is a secondary binding, so each
 * feature can bind the same contract without overwriting another.
 */
@Single(binds = [WeftDemoEntry::class])
public class GameBevyDemoEntry(
    private val session: DemoSession,
    private val controller: WeftNavController,
) : WeftDemoEntry {
    override val id: String = "game-bevy"

    override val title: String = "Bevy game engine"

    override val subtitle: String =
        "Run a Rust Bevy app inside a Weft screen and drive its cube with a SPEED, COLOR and PING HUD."

    override val badge: String = "BEVY"

    override val order: Int = 61

    @Composable
    override fun Content(onBack: () -> Unit) {
        GameBevyDemoScreen(session = session, controller = controller, onBack = onBack)
    }
}
