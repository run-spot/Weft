package run.thespot.weft.demo.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import org.koin.core.annotation.Factory
import run.thespot.weft.demo.OverviewPage
import run.thespot.weft.demo.OverviewRoute
import run.thespot.weft.navigation.WeftNavController
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavRoute
import run.thespot.weft.navigation.weftNavRoute

@Factory(binds = [WeftNavEntry::class])
public class OverviewNavEntry(
    private val controller: WeftNavController,
) : WeftNavEntry {
    override val routes: List<WeftNavRoute<out NavKey>> = listOf(weftNavRoute<OverviewRoute>())

    override fun install(scope: EntryProviderScope<NavKey>): Unit {
        scope.addEntryProvider(clazz = OverviewRoute::class, metadata = emptyMap()) { _: OverviewRoute ->
            OverviewPage(controller = controller)
        }
    }
}
