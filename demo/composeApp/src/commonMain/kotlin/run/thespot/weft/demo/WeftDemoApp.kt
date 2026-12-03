package run.thespot.weft.demo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.KoinApplication
import org.koin.compose.getKoin
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.designsystem.WeftScaffold
import run.thespot.weft.core.designsystem.WeftSnackbarHost
import run.thespot.weft.designsystem.montage.MontageDesignSystem
import run.thespot.weft.map.kakaomap.KakaoMap
import run.thespot.weft.navigation.WeftNavController
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavHost

/** Shared demo UI. The native entry points call this composable from Android and iOS. */
@Composable
public fun WeftDemoApp() {
    KoinApplication(application = { modules(DemoKoinModule().module()) }) {
        val koin = getKoin()
        // Resolve the graph once per Koin application: a new list identity would rebuild the host
        // configuration and reset the saved back stack.
        val entries = remember(koin) { koin.getAll<WeftNavEntry>() }
        val controller = remember(koin) { koin.get<WeftNavController>() }
        val session = remember(koin) { koin.get<DemoSession>() }
        // WEFT_ALLOW_MANUAL_WEFT_INSTALL: the demo installs the map only when a session supplies a
        // native app key, which cannot be expressed as a fixed Koin property.
        val weft = remember(session.activeNativeAppKey) {
            Weft {
                install(MontageDesignSystem)
                if (session.activeNativeAppKey.isNotBlank()) {
                    install(KakaoMap) {
                        nativeAppKey = session.activeNativeAppKey
                    }
                }
            }
        }

        key(weft) {
            WeftApp(weft) {
                // WeftScaffold keeps the status bar, display cutout, gesture bar, and iOS safe
                // area clear; the content applies the padding it receives.
                WeftScaffold(
                    topBar = { Header() },
                    snackbarHost = { WeftSnackbarHost(session.snackbar) },
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        DemoNavigationBar(
                            currentRoute = controller.currentRoute,
                            onSelect = { route -> controller.replaceAll(route) },
                        )
                        Spacer(Modifier.height(18.dp))
                        WeftNavHost(
                            entries = entries,
                            startRoute = OverviewRoute,
                            controller = controller,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
