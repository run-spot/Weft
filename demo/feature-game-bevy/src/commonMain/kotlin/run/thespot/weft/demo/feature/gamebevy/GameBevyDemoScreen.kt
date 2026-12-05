package run.thespot.weft.demo.feature.gamebevy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGameState
import run.thespot.weft.core.game.WeftGameView
import run.thespot.weft.core.game.rememberWeftGameController
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoGameEngine
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.game.bevy.BevyFrameStats
import run.thespot.weft.game.bevy.BevyRuntime

private val SpeedOptions = listOf(0f, 0.5f, 1f, 3f, 6f)
private val ColorOptions = listOf("#ff7a1a", "#40d0a0", "#4a8cff", "#ff4d7a", "#f2e14c")

/** The controls the HUD sends to the scene, held outside the page so a slider does not repaint it. */
private class BevySceneState {
    var speed by mutableFloatStateOf(1f)
    var color by mutableStateOf(ColorOptions.first())
    var pings by mutableIntStateOf(0)
    val messages = mutableStateListOf<String>()
}

/**
 * The Bevy capability tour.
 *
 * The demo installs exactly one game engine, so the page first lets the visitor pick which leaf the
 * app runtime holds - the same runtime rebuild the design-system page performs - and then runs the
 * real `WeftGameView` against it. With Bevy installed, the native scene takes the page's fixed
 * viewport, its fps and state badge sit in the corner of that viewport, and the SPEED, COLOR and
 * PING controls live in the panel beside it.
 *
 * The switch never resets the navigation stack: the theme does not change, so the host survives the
 * rebuild and the top bar's Back still returns to the catalog.
 */
@Composable
internal fun GameBevyDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val engine: WeftGameEngine? = LocalWeft.current.getOrNull<WeftGameEngine>()
    val bevyInstalled = engine?.id == DemoGameEngine.Bevy.id
    // A controller needs an installed engine, so it exists only while the Bevy leaf is the one the
    // app holds; without it the page still explains the switch.
    val controller = if (bevyInstalled) rememberWeftGameController() else null
    val scene = remember { BevySceneState() }

    LaunchedEffect(controller) {
        val active = controller ?: return@LaunchedEffect
        active.messages.collect { message ->
            scene.messages.add(0, "${message.target}/${message.method}: ${message.payload}")
            while (scene.messages.size > 4) scene.messages.removeAt(scene.messages.lastIndex)
        }
    }

    DemoPage(
        title = "Bevy game engine",
        subtitle = "A Bevy app on its own thread, presenting into an Android SurfaceView window.",
        onBack = onBack,
        viewport = if (bevyInstalled && controller != null) {
            {
                BevyViewport(controller = controller)
            }
        } else {
            null
        },
    ) {
        DemoCard(title = "Installed engine") {
            DemoValueRow("engine", engine?.let { "${it.displayName} · ${it.id}" } ?: "none installed")
            Spacer(Modifier.height(6.dp))
            BevyRuntimeRow()
        }

        DemoCard(
            title = "Engine switch",
            caption = "One Weft runtime installs one game engine. Switching rebuilds the runtime with the new engine and keeps this page on the back stack.",
        ) {
            DemoGameEngine.entries.forEach { option ->
                val active = session.gameEngine == option
                WeftCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        session.selectGameEngine(option)
                        session.snackbar.show("${option.label} installed")
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            WeftText(option.label, role = WeftTextRole.Label)
                            Spacer(Modifier.height(3.dp))
                            WeftText(option.note, role = WeftTextRole.Caption)
                        }
                        Spacer(Modifier.width(10.dp))
                        DemoPill(
                            label = if (active) "Installed" else "Install",
                            tone = if (active) DemoTone.Success else DemoTone.Neutral,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        if (bevyInstalled && controller != null) {
            BevyControls(controller = controller, scene = scene)
        } else {
            DemoCard(
                title = "Bevy is not installed",
                caption = "Install the Bevy engine above to run the scene; the app rebuilds its runtime and comes back to this page.",
            ) {
                WeftText(
                    text = "The demo installs one engine at a time. With ${engine?.displayName ?: "no engine"} " +
                        "installed, this page cannot render a Bevy scene.",
                    role = WeftTextRole.Body,
                )
            }
        }
    }
}

/** The native scene; only the fps and state badge sits above it. */
@Composable
private fun BevyViewport(controller: WeftGameController) {
    WeftSurface(
        modifier = Modifier.fillMaxSize(),
        shape = LocalWeftTheme.current.shapes.large,
    ) {
        WeftGameView(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
        ) {
            BevyStatusBadge(
                controller = controller,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            )
        }
    }
}

/**
 * The badge over the scene: the frames the native runner reports and the controller's state.
 *
 * It collects both streams here rather than in the page, so the native runner's twice-a-second
 * report repaints this badge alone.
 */
@Composable
private fun BevyStatusBadge(
    controller: WeftGameController,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsState()
    val frameStats by BevyRuntime.frameStats.collectAsState()
    WeftSurface(
        modifier = modifier,
        shape = LocalWeftTheme.current.shapes.pill,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeftText(
                text = if (frameStats.hasReported) frameStats.describe() else "starting",
                role = WeftTextRole.Caption,
            )
            DemoPill(
                label = state.label(),
                tone = when (state) {
                    WeftGameState.Running -> DemoTone.Success
                    is WeftGameState.Error -> DemoTone.Error
                    else -> DemoTone.Neutral
                },
            )
        }
    }
}

/** The native runner's version and load state, read where it is shown. */
@Composable
private fun BevyRuntimeRow() {
    val loadError by BevyRuntime.loadError.collectAsState()
    val engineVersion by BevyRuntime.engineVersion.collectAsState()
    DemoValueRow("bevy runtime", engineVersion ?: loadError ?: "not loaded")
}

/** SPEED, COLOR and PING plus the scene's state and message log, in the page's panel. */
@Composable
private fun BevyControls(
    controller: WeftGameController,
    scene: BevySceneState,
) {
    val state by controller.state.collectAsState()
    val theme = LocalWeftTheme.current

    DemoCard(
        title = "Scene controls",
        caption = "The cube is drawn by Bevy through wgpu; these controls send the three messages the scene answers.",
    ) {
        WeftText("SPEED", role = WeftTextRole.Caption)
        Spacer(Modifier.height(6.dp))
        // Two rows of weighted buttons: five labels never share one row, so none of them is
        // squeezed to a clipped "0.5x" on a narrow phone.
        SpeedOptions.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { option ->
                    WeftButton(
                        text = speedLabel(option),
                        onClick = {
                            scene.speed = option
                            controller.sendMessage("scene", "setSpeed", option.toString())
                        },
                        modifier = Modifier.weight(1f),
                        variant = if (scene.speed == option) {
                            WeftButtonVariant.Primary
                        } else {
                            WeftButtonVariant.Secondary
                        },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Spacer(Modifier.height(4.dp))
        WeftText("COLOR", role = WeftTextRole.Caption)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ColorOptions.forEach { hex ->
                val selected = scene.color == hex
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF000000L or hex.removePrefix("#").toLong(16)))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) theme.colors.onSurface else theme.colors.onSurfaceVariant,
                            shape = RoundedCornerShape(9.dp),
                        )
                        .clickable {
                            scene.color = hex
                            controller.sendMessage("scene", "setColor", hex)
                        },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeftText(
                text = scene.messages.firstOrNull() ?: "no message yet",
                role = WeftTextRole.Caption,
                modifier = Modifier.weight(1f),
            )
            WeftButton(
                text = "PING",
                onClick = {
                    scene.pings += 1
                    controller.sendMessage("scene", "ping", scene.pings.toString())
                },
                variant = WeftButtonVariant.Secondary,
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WeftButton(
                text = "Pause",
                onClick = { controller.pause() },
                modifier = Modifier.weight(1f),
                variant = WeftButtonVariant.Secondary,
            )
            WeftButton(
                text = "Resume",
                onClick = { controller.resume() },
                modifier = Modifier.weight(1f),
                variant = WeftButtonVariant.Secondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        DemoValueRow("state", state.label())
        Spacer(Modifier.height(6.dp))
        DemoValueRow("last message", scene.messages.firstOrNull() ?: "—")

        if (scene.messages.size > 1) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                scene.messages.drop(1).forEach { message ->
                    WeftText(message, role = WeftTextRole.Caption)
                }
            }
        }

        val error = (state as? WeftGameState.Error)?.message
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            WeftText(error, role = WeftTextRole.Caption, color = theme.colors.error)
        }
    }
}

/** `93.2 fps · 640 frames`, without the JVM-only `String.format` a shared source set cannot use. */
private fun BevyFrameStats.describe(): String =
    "${(framesPerSecond * 10f).toInt() / 10.0} fps · $frameCount frames"

private fun WeftGameState.label(): String = when (this) {
    WeftGameState.Initializing -> "initializing"
    is WeftGameState.Loading -> "loading"
    WeftGameState.Running -> "running"
    WeftGameState.Paused -> "paused"
    is WeftGameState.Error -> "error"
    is WeftGameState.Unsupported -> "unsupported"
}

private fun speedLabel(option: Float): String = when {
    option == 0f -> "0x"
    option % 1f == 0f -> "${option.toInt()}x"
    else -> "${option}x"
}

@Preview
@Composable
private fun GameBevyDemoScreenPreview() {
    DemoPreview {
        GameBevyDemoScreen(
            session = remember { DemoSession() },
            onBack = {},
        )
    }
}
