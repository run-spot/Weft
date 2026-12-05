package run.thespot.weft.demo.feature.gamebevy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGameState
import run.thespot.weft.core.game.WeftGameView
import run.thespot.weft.core.game.rememberWeftGameController
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoDetailRoute
import run.thespot.weft.demo.core.DemoGameEngine
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.game.bevy.BevyFrameStats
import run.thespot.weft.game.bevy.BevyRuntime
import run.thespot.weft.navigation.WeftNavController

private val SpeedOptions = listOf(0f, 0.5f, 1f, 3f, 6f)
private val ColorOptions = listOf("#ff7a1a", "#40d0a0", "#4a8cff", "#ff4d7a", "#f2e14c")

/**
 * The Bevy capability tour.
 *
 * The demo installs exactly one game engine, so the page first lets the visitor pick which leaf the
 * app runtime holds - the same runtime rebuild the design-system page performs - and then runs the
 * real `WeftGameView` against it. With Bevy installed, the surface is the native Bevy scene and the
 * HUD over it sends the three messages the scene answers: `setSpeed`, `setColor` and `ping`.
 */
@Composable
internal fun GameBevyDemoScreen(
    session: DemoSession,
    controller: WeftNavController,
    onBack: () -> Unit,
) {
    val weft = LocalWeft.current
    val engine: WeftGameEngine? = weft.getOrNull<WeftGameEngine>()
    val frameStats by BevyRuntime.frameStats.collectAsState()
    val loadError by BevyRuntime.loadError.collectAsState()
    val engineVersion by BevyRuntime.engineVersion.collectAsState()

    DemoPage(
        title = "Bevy game engine",
        subtitle = "A Bevy app on its own thread, presenting into an Android SurfaceView window.",
        onBack = onBack,
    ) {
        DemoCard(title = "Installed engine") {
            DemoValueRow("engine", engine?.let { "${it.displayName} · ${it.id}" } ?: "none installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("bevy runtime", engineVersion ?: loadError ?: "not loaded")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("fps", if (frameStats.hasReported) frameStats.describe() else "—")
        }

        DemoCard(
            title = "Engine switch",
            caption = "One Weft runtime installs one game engine. Switching rebuilds the runtime, so the scene starts from the new engine and this page restates its route.",
        ) {
            DemoGameEngine.entries.forEach { option ->
                val active = session.gameEngine == option
                WeftCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        session.selectGameEngine(option)
                        controller.replaceAll(DemoDetailRoute("game-bevy"))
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

        if (engine?.id == "bevy") {
            BevySceneCard()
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

/** The real surface plus the SPEED/COLOR/PING HUD the native scene answers. */
@Composable
private fun BevySceneCard() {
    val controller = rememberWeftGameController()
    val state by controller.state.collectAsState()
    val frameStats by BevyRuntime.frameStats.collectAsState()
    var speed by remember { mutableFloatStateOf(1f) }
    var color by remember { mutableStateOf(ColorOptions.first()) }
    var pings by remember { mutableIntStateOf(0) }
    val messages = remember { mutableStateListOf<String>() }

    LaunchedEffect(controller) {
        controller.messages.collect { message ->
            messages.add(0, "${message.target}/${message.method}: ${message.payload}")
            while (messages.size > 4) messages.removeAt(messages.lastIndex)
        }
    }

    DemoCard(
        title = "Scene",
        caption = "The cube is drawn by Bevy through wgpu; this panel is ordinary Compose above the surface.",
    ) {
        WeftGameView(
            controller = controller,
            modifier = Modifier.fillMaxWidth().height(320.dp),
        ) {
            WeftSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WeftText(
                            text = if (frameStats.hasReported) {
                                frameStats.describe()
                            } else {
                                "waiting for the first frame"
                            },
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

                    WeftText("SPEED", role = WeftTextRole.Caption)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SpeedOptions.forEach { option ->
                            WeftButton(
                                text = speedLabel(option),
                                onClick = {
                                    speed = option
                                    controller.sendMessage("scene", "setSpeed", option.toString())
                                },
                                variant = if (speed == option) WeftButtonVariant.Primary else WeftButtonVariant.Secondary,
                            )
                        }
                    }

                    WeftText("COLOR", role = WeftTextRole.Caption)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ColorOptions.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFF000000L or hex.removePrefix("#").toLong(16)))
                                    .border(
                                        width = if (color == hex) 2.dp else 1.dp,
                                        color = if (color == hex) Color.White else Color(0x66FFFFFF),
                                        shape = RoundedCornerShape(9.dp),
                                    )
                                    .clickable {
                                        color = hex
                                        controller.sendMessage("scene", "setColor", hex)
                                    },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WeftText(
                            text = messages.firstOrNull() ?: "no message yet",
                            role = WeftTextRole.Caption,
                        )
                        WeftButton(
                            text = "PING",
                            onClick = {
                                pings += 1
                                controller.sendMessage("scene", "ping", pings.toString())
                            },
                            variant = WeftButtonVariant.Secondary,
                        )
                    }
                }
            }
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
        DemoValueRow("last message", messages.firstOrNull() ?: "—")

        if (messages.size > 1) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                messages.drop(1).forEach { message ->
                    WeftText(message, role = WeftTextRole.Caption)
                }
            }
        }

        val error = (state as? WeftGameState.Error)?.message
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            WeftText(error, role = WeftTextRole.Caption, color = Color(0xFFFF6B6B))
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
            controller = remember { WeftNavController() },
            onBack = {},
        )
    }
}
