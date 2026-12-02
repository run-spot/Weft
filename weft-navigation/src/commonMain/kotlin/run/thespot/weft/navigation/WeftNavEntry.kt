package run.thespot.weft.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * One feature's contribution to the app navigation graph.
 *
 * A feature declares its `@Serializable` [NavKey] routes, annotates its implementation with Koin's
 * `@Factory`, takes the dependencies its entries need through the constructor, and registers its
 * entries here. The app host collects every implementation with `koin.getAll<WeftNavEntry>()` and
 * never names a feature module.
 */
public interface WeftNavEntry {
    /** Routes this entry registers, used to build the polymorphic [NavKey] serializers module. */
    public val routes: List<WeftNavRoute<out NavKey>>

    /** Registers this feature's entries into [scope]. */
    public fun install(scope: EntryProviderScope<NavKey>): Unit
}
