package run.thespot.weft.demo

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import run.thespot.weft.demo.core.DemoCoreKoinModule
import run.thespot.weft.demo.feature.ads.AdsDemoKoinModule
import run.thespot.weft.demo.feature.biometrics.BiometricsDemoKoinModule
import run.thespot.weft.demo.feature.billing.BillingDemoKoinModule
import run.thespot.weft.demo.feature.designsystem.DesignSystemDemoKoinModule
import run.thespot.weft.demo.feature.gamebevy.GameBevyDemoKoinModule
import run.thespot.weft.demo.feature.map.MapDemoKoinModule
import run.thespot.weft.demo.feature.media.MediaDemoKoinModule
import run.thespot.weft.demo.feature.navigation.NavigationDemoKoinModule
import run.thespot.weft.demo.feature.platform.PlatformDemoKoinModule
import run.thespot.weft.demo.feature.push.PushDemoKoinModule
import run.thespot.weft.demo.feature.sensors.SensorsDemoKoinModule
import run.thespot.weft.demo.feature.webview.WebViewDemoKoinModule

/**
 * Koin definitions owned by the demo app: the shared navigation controller and the one navigation
 * entry that hosts the catalog and the shared detail route.
 */
@Module(
    includes = [
        DemoCoreKoinModule::class,
        DesignSystemDemoKoinModule::class,
        WebViewDemoKoinModule::class,
        MapDemoKoinModule::class,
        NavigationDemoKoinModule::class,
        SensorsDemoKoinModule::class,
        PushDemoKoinModule::class,
        PlatformDemoKoinModule::class,
        GameBevyDemoKoinModule::class,
        AdsDemoKoinModule::class,
        BillingDemoKoinModule::class,
        MediaDemoKoinModule::class,
        BiometricsDemoKoinModule::class,
    ],
)
@ComponentScan
@Configuration
public class DemoAppKoinModule
