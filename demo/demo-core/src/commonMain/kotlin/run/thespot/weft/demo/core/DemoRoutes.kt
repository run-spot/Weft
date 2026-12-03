package run.thespot.weft.demo.core

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The demo catalog, the root of the demo app's back stack. */
@Serializable
public data object DemoCatalogRoute : NavKey

/**
 * The screen of the [WeftDemoEntry] identified by [id].
 *
 * The app has one detail route instead of one route per feature: the catalog resolves the entry
 * from Koin and draws its [WeftDemoEntry.Content], so a new demo feature never adds a route.
 */
@Serializable
public data class DemoDetailRoute(
    public val id: String,
) : NavKey
