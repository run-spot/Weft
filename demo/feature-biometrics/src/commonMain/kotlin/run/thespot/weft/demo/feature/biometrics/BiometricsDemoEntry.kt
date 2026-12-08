package run.thespot.weft.demo.feature.biometrics

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.DemoVaultLock
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the biometrics tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class BiometricsDemoEntry(
    private val vault: DemoVaultLock,
) : WeftDemoEntry {
    override val id: String = "biometrics"

    override val title: String = "Biometrics"

    override val subtitle: String =
        "The platform prompt and the platform secure store through weft-biometrics, with a vault it unlocks."

    override val badge: String = "BIO"

    override val order: Int = 81

    @Composable
    override fun Content(onBack: () -> Unit) {
        BiometricsDemoScreen(vault = vault, onBack = onBack)
    }
}
