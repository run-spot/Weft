package run.thespot.weft.demo.feature.map

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the map tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class MapDemoEntry(
    private val session: DemoSession,
) : WeftDemoEntry {
    override val id: String = "map"

    override val title: String = "Map"

    override val subtitle: String =
        "Install Kakao Maps or NAVER Maps, jump between camera presets, and read the camera state."

    override val badge: String = "MAP"

    override val order: Int = 30

    @Composable
    override fun Content(onBack: () -> Unit) {
        MapDemoScreen(session = session, onBack = onBack)
    }
}
