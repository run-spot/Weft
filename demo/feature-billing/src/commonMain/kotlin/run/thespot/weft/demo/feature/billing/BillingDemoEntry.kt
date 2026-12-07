package run.thespot.weft.demo.feature.billing

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the billing tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class BillingDemoEntry(
    private val session: DemoSession,
) : WeftDemoEntry {
    override val id: String = "billing"

    override val title: String = "Billing"

    override val subtitle: String =
        "Purchases, restore and completion through weft-billing, with a mock store and the platform store."

    override val badge: String = "PAY"

    override val order: Int = 71

    @Composable
    override fun Content(onBack: () -> Unit) {
        BillingDemoScreen(session = session, onBack = onBack)
    }
}
