package run.thespot.weft.bluetooth.koin

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single
import run.thespot.weft.bluetooth.Bluetooth
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution

/** Koin contribution for the native Bluetooth Low Energy capability. */
@Single
public class BluetoothWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(Bluetooth)
    }
}

/** Koin module that exposes this artifact's Weft contribution. */
@Module
@ComponentScan
@Configuration
public class BluetoothKoinModule
