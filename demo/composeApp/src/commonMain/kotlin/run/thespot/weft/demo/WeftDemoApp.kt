package run.thespot.weft.demo

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.koin.compose.KoinApplication
import org.koin.compose.getKoin
import run.thespot.weft.bluetooth.Bluetooth
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.designsystem.WeftScaffold
import run.thespot.weft.core.designsystem.WeftSnackbarHost
import run.thespot.weft.demo.core.DemoCatalogRoute
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.map.kakaomap.KakaoMap
import run.thespot.weft.navigation.WeftNavController
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavHost
import run.thespot.weft.sensor.gps.Gps

/**
 * The demo shell. Android and iOS entry points call this composable.
 *
 * The app builds one Weft runtime and renders one navigation host:
 *
 * 1. Koin loads the contract module, the app module, and one module per demo feature.
 * 2. `getAll<WeftDemoEntry>()` collects every feature's demo, so the shell lists capabilities it does
 *    not know by name.
 * 3. The runtime installs exactly one design system and one game engine - the ones the demo pages
 *    select - plus the map provider (only once a key exists) and the two sensors.
 *
 * Changing the design system or installing the map provider rebuilds the runtime with
 * `remember(key)`. The host stays in the same composition, so its saved back stack normally
 * survives; a screen that drives such a change re-states its route, so a recreated host cannot leave
 * the user with an empty history.
 */
@Composable
public fun WeftDemoApp() {
    KoinApplication(
        application = {
            modules(DemoAppKoinModule().module())
        },
    ) {
        val koin = getKoin()
        // Resolve the graph once per Koin application: a new entries identity would rebuild the
        // navigation configuration and reset the saved back stack.
        val navEntries = remember(koin) { koin.getAll<WeftNavEntry>() }
        val controller = remember(koin) { koin.get<WeftNavController>() }
        val session = remember(koin) { koin.get<DemoSession>() }

        val designSystem = session.designSystem
        val gameEngine = session.gameEngine
        val kakaoKey = session.activeNativeAppKey
        // WEFT_ALLOW_MANUAL_WEFT_INSTALL: the demo runtime is configuration, not feature wiring -
        // the design system is chosen at runtime and the map provider exists only after a key is
        // supplied, neither of which can be a fixed Koin property.
        val weft = remember(designSystem, gameEngine, kakaoKey) {
            Weft {
                install(designSystem.plugin)
                if (kakaoKey.isNotBlank()) {
                    install(KakaoMap) {
                        nativeAppKey = kakaoKey
                    }
                }
                install(Gps)
                install(Bluetooth)
                gameEngine.installer(this)
            }
        }

        WeftApp(weft) {
            WeftScaffold(
                snackbarHost = { WeftSnackbarHost(session.snackbar) },
            ) { innerPadding ->
                WeftNavHost(
                    entries = navEntries,
                    startRoute = DemoCatalogRoute,
                    controller = controller,
                    // The app scaffold owns the window insets; consuming them here keeps each
                    // demo screen's own scaffold from adding a second status-bar gap.
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                )
            }
        }
    }
}
