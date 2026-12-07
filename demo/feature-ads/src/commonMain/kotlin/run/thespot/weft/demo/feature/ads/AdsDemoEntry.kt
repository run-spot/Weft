package run.thespot.weft.demo.feature.ads

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the ads tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class AdsDemoEntry(
    private val session: DemoSession,
) : WeftDemoEntry {
    override val id: String = "ads"

    override val title: String = "Ads"

    override val subtitle: String =
        "Banner, interstitial and rewarded placements through weft-ads, filled with Google's test ad units."

    override val badge: String = "ADS"

    override val order: Int = 70

    @Composable
    override fun Content(onBack: () -> Unit) {
        AdsDemoScreen(session = session, onBack = onBack)
    }
}
