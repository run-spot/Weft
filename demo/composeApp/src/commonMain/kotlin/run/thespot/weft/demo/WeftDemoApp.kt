package run.thespot.weft.demo

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.koin.compose.KoinApplication
import org.koin.compose.getKoin
import run.thespot.weft.biometrics.Biometrics
import run.thespot.weft.bluetooth.Bluetooth
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.designsystem.WeftScaffold
import run.thespot.weft.core.designsystem.WeftSnackbarHost
import run.thespot.weft.demo.core.DemoCatalogRoute
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.feature.navigation.DemoNavTransitionSpike
import run.thespot.weft.navigation.WeftNavController
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavHost
import run.thespot.weft.push.LocalPush
import run.thespot.weft.sensor.gps.Gps

/**
 * The demo shell. Android and iOS entry points call this composable.
 *
 * The app builds one Weft runtime and renders one navigation host:
 *
 * 1. Koin loads the contract module, the app module, and one module per demo feature.
 * 2. `getAll<WeftDemoEntry>()` collects every feature's demo, so the shell lists capabilities it does
 *    not know by name.
 * 3. The runtime installs exactly one design system, one game engine, and (only after the map page
 *    collected a key) one map provider - the ones the demo pages select - plus the two sensors and
 *    the local push runtime.
 *
 * Changing the design system, the game engine, or the map provider rebuilds the runtime with
 * `remember(key)`. The host is not wrapped in `key(weft)`, so a rebuild that leaves the theme in
 * place keeps the saved back stack and the current screen; the demo pages never reset that stack
 * themselves, so the top bar's Back and the system back gesture always return to the catalog.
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
        val mapProvider = session.mapProvider
        val mapKey = session.activeMapKey
        // WEFT_ALLOW_MANUAL_WEFT_INSTALL: the demo runtime is configuration, not feature wiring -
        // the design system, the engine and the map provider are chosen at runtime (the provider
        // only exists after a key is supplied), none of which can be a fixed Koin property.
        val weft = remember(designSystem, gameEngine, mapProvider, mapKey) {
            Weft {
                install(designSystem.plugin)
                if (mapProvider != null && mapKey.isNotBlank()) {
                    mapProvider.installer(this, mapKey)
                }
                install(Gps)
                install(Bluetooth)
                // LocalPush keeps weft-push installed without a Google services file, so the push
                // demo can read the permission and post a notification. Remote delivery would
                // replace it with FirebasePush; both provide PushPlugin.
                install(LocalPush)
                // The biometric prompt and the platform secure store are a capability the app
                // installs; the demo's vault names the store so the Keychain service and the
                // Android preferences file are the demo's own.
                install(Biometrics) {
                    secureStoreName = "weft-demo-vault"
                }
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
                    // The transition spike's two switches; the navigation tour changes them live, so
                    // one recording session covers every motion with and without the bar signal.
                    motion = DemoNavTransitionSpike.motion,
                    barLeavesWithScene = DemoNavTransitionSpike.barLeavesWithScene,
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
