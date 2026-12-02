package run.thespot.weft.demo.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import org.koin.core.annotation.Factory
import run.thespot.weft.demo.DemoSession
import run.thespot.weft.demo.MapPage
import run.thespot.weft.demo.MapRoute
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavRoute
import run.thespot.weft.navigation.weftNavRoute

@Factory(binds = [WeftNavEntry::class])
public class MapNavEntry(
    private val session: DemoSession,
) : WeftNavEntry {
    override val routes: List<WeftNavRoute<out NavKey>> = listOf(weftNavRoute<MapRoute>())

    override fun install(scope: EntryProviderScope<NavKey>): Unit {
        scope.addEntryProvider(clazz = MapRoute::class, metadata = emptyMap()) { _: MapRoute ->
            MapPage(session = session)
        }
    }
}
