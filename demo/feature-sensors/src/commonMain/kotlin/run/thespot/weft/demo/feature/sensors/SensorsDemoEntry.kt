package run.thespot.weft.demo.feature.sensors

import androidx.compose.runtime.Composable
import org.koin.core.annotation.Single
import run.thespot.weft.demo.core.WeftDemoEntry

/** Registers the sensor tour with the demo catalog. */
@Single(binds = [WeftDemoEntry::class])
public class SensorsDemoEntry : WeftDemoEntry {
    override val id: String = "sensors"

    override val title: String = "Sensors"

    override val subtitle: String =
        "Stream GPS updates and scan BLE peripherals, including the typed permission failures."

    override val badge: String = "SENSOR"

    override val order: Int = 50

    @Composable
    override fun Content(onBack: () -> Unit) {
        SensorsDemoScreen(onBack = onBack)
    }
}
