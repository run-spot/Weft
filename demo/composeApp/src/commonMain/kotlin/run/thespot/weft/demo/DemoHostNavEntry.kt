package run.thespot.weft.demo

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import org.koin.core.annotation.Factory
import run.thespot.weft.demo.core.DemoCatalogRoute
import run.thespot.weft.demo.core.DemoDetailRoute
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.WeftDemoEntry
import run.thespot.weft.navigation.WeftNavController
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavRoute
import run.thespot.weft.navigation.weftNavRoute

/**
 * The demo app's only navigation entry.
 *
 * It owns two routes - the catalog and the shared detail route - and resolves the detail screen from
 * the collected [WeftDemoEntry] list, so a new capability demo adds a module and never a route. The
 * list is injected by Koin from every feature module's `@Single(binds = [WeftDemoEntry::class])`
 * binding.
 */
@Factory(binds = [WeftNavEntry::class])
public class DemoHostNavEntry(
    private val entries: List<WeftDemoEntry>,
    private val session: DemoSession,
    private val controller: WeftNavController,
) : WeftNavEntry {
    override val routes: List<WeftNavRoute<out NavKey>> = listOf(
        weftNavRoute<DemoCatalogRoute>(),
        weftNavRoute<DemoDetailRoute>(),
    )

    override fun install(scope: EntryProviderScope<NavKey>) {
        scope.addEntryProvider(clazz = DemoCatalogRoute::class, metadata = emptyMap()) { _: DemoCatalogRoute ->
            DemoCatalogScreen(
                entries = entries,
                session = session,
                onOpen = { entry -> controller.push(DemoDetailRoute(entry.id)) },
            )
        }
        scope.addEntryProvider(clazz = DemoDetailRoute::class, metadata = emptyMap()) { route: DemoDetailRoute ->
            val entry = entries.firstOrNull { it.id == route.id }
            if (entry == null) {
                MissingDemoScreen(onBack = { controller.pop() })
            } else {
                DemoDetailScreen(entry = entry, onBack = { controller.pop() })
            }
        }
    }
}

/** Draws one demo screen and gives it the catalog as its back action. */
@Composable
private fun DemoDetailScreen(
    entry: WeftDemoEntry,
    onBack: () -> Unit,
) {
    entry.Content(onBack = onBack)
}
