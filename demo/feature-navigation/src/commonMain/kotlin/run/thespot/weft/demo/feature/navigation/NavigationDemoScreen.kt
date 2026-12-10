package run.thespot.weft.demo.feature.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftSwitch
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoCatalogRoute
import run.thespot.weft.demo.core.DemoDesignSystem
import run.thespot.weft.demo.core.DemoDetailRoute
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.navigation.WeftNavController
import run.thespot.weft.navigation.WeftNavMotion

/**
 * The navigation tour.
 *
 * The back stack belongs to the `WeftNavHost` the app renders; this screen receives the same
 * `WeftNavController` through Koin and can push, pop, and reset it. The host publishes what it
 * renders, so the screen collects `backStack` and `attached` instead of sampling the depth after
 * each command: a push from this screen, the bar's Back, and the system's own back gesture all
 * arrive as a new list, and nothing here has to remember to refresh.
 */
@Composable
internal fun NavigationDemoScreen(
    controller: WeftNavController,
    onBack: () -> Unit,
) {
    val backStack by controller.backStack.collectAsState()
    val attached by controller.attached.collectAsState()

    DemoPage(
        title = "Navigation",
        subtitle = "The app renders one WeftNavHost; each feature contributes entries through Koin.",
        onBack = onBack,
    ) {
        DemoCard(
            title = "Back stack",
            caption = "The host publishes the stack it renders, so these values follow a push from " +
                "any side - this screen, the bar's Back, or a system back gesture.",
        ) {
            DemoValueRow("attached", attached.toString())
            Spacer(Modifier.height(6.dp))
            DemoValueRow("depth", backStack.size.toString())
            Spacer(Modifier.height(6.dp))
            DemoValueRow("current route", controller.currentRoute?.toString() ?: "-")
            Spacer(Modifier.height(10.dp))
            WeftText(
                "A depth of 1 is the catalog. Every demo screen adds one entry above it.",
                role = WeftTextRole.Caption,
            )
            if (backStack.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                backStack.forEachIndexed { index, route ->
                    WeftText(
                        text = "[$index] $route",
                        role = WeftTextRole.Caption,
                    )
                }
            }
        }

        DemoCard(
            title = "Commands",
            caption = "Push adds this screen again, pop removes the top entry, and reset returns to the catalog.",
        ) {
            WeftButton(
                text = "Push this demo again",
                onClick = { controller.push(DemoDetailRoute("navigation")) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = "Pop",
                    enabled = backStack.size > 1,
                    onClick = { controller.pop() },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
                WeftButton(
                    text = "Back to catalog",
                    onClick = { controller.replaceAll(DemoCatalogRoute) },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
            }
        }

        DemoCard(
            title = "Transition spike",
            caption = "The host's motion, and whether a scene's bar is told it is leaving. Record one " +
                "push, one pop and one edge swipe per combination: a bar drawn as a platform view " +
                "cannot scale with a scene that is on its way out, and the glass bars are exactly that.",
        ) {
            WeftNavMotion.entries.forEach { motion ->
                val selected = DemoNavTransitionSpike.motion == motion
                WeftButton(
                    text = motion.name,
                    onClick = { DemoNavTransitionSpike.motion = motion },
                    modifier = Modifier.fillMaxWidth(),
                    variant = if (selected) WeftButtonVariant.Primary else WeftButtonVariant.Secondary,
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeftText(
                    text = "bar leaves with scene",
                    role = WeftTextRole.Label,
                    modifier = Modifier.weight(1f),
                )
                WeftSwitch(
                    checked = DemoNavTransitionSpike.barLeavesWithScene,
                    onCheckedChange = { DemoNavTransitionSpike.barLeavesWithScene = it },
                )
            }
        }

        DemoCard(title = "How the host is wired") {
            WeftText(
                text = "Each demo feature binds WeftDemoEntry. The app collects them with koin.getAll and " +
                    "installs one WeftNavEntry that owns the catalog and the shared detail route, so the " +
                    "host names no feature screen.",
                role = WeftTextRole.Body,
            )
        }
    }
}

/** The preview has no Koin host, so it renders the screen against a paused, detached controller. */
@Preview
@Composable
private fun NavigationDemoScreenPreview() {
    val weft = remember { Weft { install(DemoDesignSystem.Montage.plugin) } }
    WeftApp(weft) {
        NavigationDemoScreen(
            controller = remember { WeftNavController() },
            onBack = {},
        )
    }
}
