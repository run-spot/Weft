package run.thespot.weft.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftScaffold
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.designsystem.WeftTopBar
import run.thespot.weft.core.map.MapPlugin
import run.thespot.weft.demo.core.DemoBackButton
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.demo.core.WeftDemoEntry

/**
 * The catalog: every demo entry the app collected from Koin, in [WeftDemoEntry.order], under the
 * cluster that order belongs to.
 *
 * The screen names no feature module. A module that binds a [WeftDemoEntry] appears here on the next
 * launch, which is the point of the module-per-capability layout: the demo app is a shell around
 * registrations it does not know.
 *
 * The home is a status strip, then the clusters, then the explanation: what the app runs is one
 * glance at the top, the twelve demos read as five groups instead of a flat list, and the paragraph
 * about how a demo is contributed sits where a reader who wants it can find it.
 */
@Composable
internal fun DemoCatalogScreen(
    entries: List<WeftDemoEntry>,
    session: DemoSession,
    onOpen: (WeftDemoEntry) -> Unit,
) {
    val sorted = remember(entries) { entries.sortedBy { it.order } }
    val clustered = remember(sorted) {
        CatalogClusters
            .map { cluster -> cluster to sorted.filter { it.order in cluster.orders } }
            .filter { (_, members) -> members.isNotEmpty() }
    }
    val weft = LocalWeft.current
    val theme = LocalWeftTheme.current
    val installedProvider = if (weft.getOrNull<MapPlugin>() != null) session.mapProvider?.label else null

    WeftScaffold(
        topBar = { WeftTopBar(title = "Weft Demo") },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "status") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DemoPill(theme.designSystemId, DemoTone.Notice)
                    DemoPill(session.gameEngine.label, DemoTone.Neutral)
                    DemoPill("${sorted.size} demos", DemoTone.Success)
                }
            }

            clustered.forEach { (cluster, members) ->
                item(key = "cluster-${cluster.label}") {
                    WeftText(
                        text = cluster.label,
                        role = WeftTextRole.Caption,
                        modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                    )
                }
                items(members, key = { it.id }) { entry ->
                    DemoEntryCard(entry = entry, onClick = { onOpen(entry) })
                }
            }

            item(key = "about") {
                WeftCard(modifier = Modifier.fillMaxWidth()) {
                    WeftText("About this catalog", role = WeftTextRole.Title)
                    Spacer(Modifier.height(8.dp))
                    WeftText(
                        text = "Each capability module contributes its own demo screen through Koin. " +
                            "The app collects them with getAll<WeftDemoEntry>() and lists them here.",
                        role = WeftTextRole.Body,
                    )
                    Spacer(Modifier.height(12.dp))
                    DemoValueRow("map provider", installedProvider?.let { "$it installed" } ?: "not installed")
                    Spacer(Modifier.height(6.dp))
                    DemoValueRow("health checks", weft.healthChecks().size.toString())
                }
            }

            item(key = "footer") {
                Spacer(Modifier.height(4.dp))
                WeftText(
                    text = "A demo module is a Gradle module plus one @Single(binds = [WeftDemoEntry::class]) " +
                        "binding. Nothing in this list is hard-coded.",
                    role = WeftTextRole.Caption,
                )
            }
        }
    }
}

/**
 * One home cluster: a heading and the `WeftDemoEntry.order` range its demos occupy.
 *
 * The order already carries the cluster - the twelve demos occupy 10 to 81 in five bands - so the
 * catalog reads the groups out of the order instead of asking every feature module for a category,
 * and a new module joins a cluster by picking an order inside its band. The bands are contiguous,
 * so every order lands in exactly one cluster.
 */
private class CatalogCluster(val label: String, val orders: IntRange)

/**
 * The clusters the home shows, in reading order.
 *
 * `design-system` (10) and `webview` (20) share the first band: both are about the UI surface the
 * app itself draws, one showing the components and one showing the view that fills a page.
 */
private val CatalogClusters = listOf(
    CatalogCluster("Interface", Int.MIN_VALUE..29),
    CatalogCluster("Map and navigation", 30..49),
    CatalogCluster("Platform", 50..69),
    CatalogCluster("Commerce", 70..79),
    CatalogCluster("Media and security", 80..Int.MAX_VALUE),
)

/** One catalog row: badge, title, subtitle, and the capability tag. */
@Composable
private fun DemoEntryCard(
    entry: WeftDemoEntry,
    onClick: () -> Unit,
) {
    WeftCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DemoPill(entry.badge, DemoTone.Notice)
                    Spacer(Modifier.width(8.dp))
                    WeftText(entry.title, role = WeftTextRole.Label)
                }
                Spacer(Modifier.height(6.dp))
                WeftText(entry.subtitle, role = WeftTextRole.Caption)
            }
            Spacer(Modifier.width(10.dp))
            WeftText("›", role = WeftTextRole.Title)
        }
    }
}

/** Shown when a route names an entry that is no longer registered. */
@Composable
internal fun MissingDemoScreen(onBack: () -> Unit) {
    WeftScaffold(
        topBar = {
            WeftTopBar(
                title = "Weft Demo",
                navigationIcon = { DemoBackButton(onBack = onBack) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            WeftText("This demo is not registered", role = WeftTextRole.Title)
            Spacer(Modifier.height(8.dp))
            WeftText(
                "The route points at an entry no module bound. Check the app's Koin module list.",
                role = WeftTextRole.Body,
            )
            Spacer(Modifier.height(14.dp))
            WeftButton(text = "Back to catalog", onClick = onBack, modifier = Modifier.fillMaxWidth(), variant = WeftButtonVariant.Secondary)
        }
    }
}

/** A stand-in entry so the catalog preview shows a real row without the Koin graph. */
private class PreviewDemoEntry(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val badge: String,
    override val order: Int,
) : WeftDemoEntry {
    @Composable
    override fun Content(onBack: () -> Unit): Unit = Unit
}

@Preview
@Composable
private fun DemoCatalogScreenPreview() {
    DemoPreview {
        DemoCatalogScreen(
            entries = listOf(
                PreviewDemoEntry(
                    id = "preview-ui",
                    title = "Design system",
                    subtitle = "Switch between Montage, Material 3 and MIUIX at runtime.",
                    badge = "UI",
                    order = 10,
                ),
                PreviewDemoEntry(
                    id = "preview-bevy",
                    title = "Bevy game engine",
                    subtitle = "Run a Rust Bevy app inside a Weft screen.",
                    badge = "BEVY",
                    order = 61,
                ),
            ),
            session = remember { DemoSession() },
            onOpen = {},
        )
    }
}
