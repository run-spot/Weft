package run.thespot.weft.demo.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import org.koin.core.annotation.Factory
import run.thespot.weft.demo.CapabilityStatusPage
import run.thespot.weft.demo.PushRoute
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavRoute
import run.thespot.weft.navigation.weftNavRoute

@Factory(binds = [WeftNavEntry::class])
public class PushNavEntry : WeftNavEntry {
    override val routes: List<WeftNavRoute<out NavKey>> = listOf(weftNavRoute<PushRoute>())

    override fun install(scope: EntryProviderScope<NavKey>): Unit {
        scope.addEntryProvider(clazz = PushRoute::class, metadata = emptyMap()) { _: PushRoute ->
            CapabilityStatusPage(
                title = "Push",
                artifact = "run.thespot.weft:weft-push",
                milestone = "M0 · build and publication scaffold",
                message = "This module does not expose a push registration or notification API yet, so there is no push flow to run in the demo.",
            )
        }
    }
}
