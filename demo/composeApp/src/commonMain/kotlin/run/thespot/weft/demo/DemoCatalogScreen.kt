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
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.demo.core.WeftDemoEntry

/**
 * The catalog: every demo entry the app collected from Koin, in [WeftDemoEntry.order].
 *
 * The screen names no feature module. A module that binds a [WeftDemoEntry] appears here on the next
 * launch, which is the point of the module-per-capability layout: the demo app is a shell around
 * registrations it does not know.
 */
@Composable
internal fun DemoCatalogScreen(
    entries: List<WeftDemoEntry>,
    session: DemoSession,
    onOpen: (WeftDemoEntry) -> Unit,
) {
    val sorted = remember(entries) { entries.sortedBy { it.order } }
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
            item {
                WeftCard(modifier = Modifier.fillMaxWidth()) {
                    WeftText("Capability catalog", role = WeftTextRole.Headline)
                    Spacer(Modifier.height(8.dp))
                    WeftText(
                        text = "Each capability module contributes its own demo screen through Koin. " +
                            "The app collects them with getAll<WeftDemoEntry>() and lists them here.",
                        role = WeftTextRole.Body,
                    )
                    Spacer(Modifier.height(14.dp))
                    DemoValueRow("design system", theme.designSystemId)
                    Spacer(Modifier.height(6.dp))
                    DemoValueRow("game engine", session.gameEngine.label)
                    Spacer(Modifier.height(6.dp))
                    DemoValueRow("map provider", installedProvider?.let { "$it installed" } ?: "not installed")
                    Spacer(Modifier.height(6.dp))
                    DemoValueRow("demos discovered", sorted.size.toString())
                    Spacer(Modifier.height(6.dp))
                    DemoValueRow("health checks", weft.healthChecks().size.toString())
                }
            }

            items(sorted, key = { it.id }) { entry ->
                DemoEntryCard(entry = entry, onClick = { onOpen(entry) })
            }

            item {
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
                navigationIcon = {
                    WeftButton(text = "Back", onClick = onBack, variant = WeftButtonVariant.Text)
                },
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
                    id = "preview",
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
