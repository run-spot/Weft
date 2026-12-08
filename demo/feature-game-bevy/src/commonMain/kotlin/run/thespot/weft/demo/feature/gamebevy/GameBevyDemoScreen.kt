package run.thespot.weft.demo.feature.gamebevy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import run.thespot.weft.demo.core.DemoChipRow
import run.thespot.weft.demo.core.DemoGameEngine
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoSurfacePage
import run.thespot.weft.demo.core.DemoSwatchRow
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.game.bevy.BevyFrameStats
import run.thespot.weft.game.bevy.BevyRuntime

private val SpeedOptions = listOf(0f, 0.5f, 1f, 3f, 6f)
private val ColorOptions = listOf("#ff7a1a", "#40d0a0", "#4a8cff", "#ff4d7a", "#f2e14c")

/**
 * The collapsed band of the scene sheet: the engine line plus the navigation-bar inset the sheet
 * draws inside its own height.
 */
private val BevyPeekHeight = 112.dp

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
 * real `WeftGameView` against it. The scene is the page: it fills the screen and the SPEED, COLOR and
 * PING controls sit in a persistent sheet over it, the way a game's HUD and its settings do in a
 * Korean app. The engine switch stays in that sheet too, so a visitor who has not installed Bevy can
 * still install it without leaving the screen.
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
    var sheetExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(controller) {
        val active = controller ?: return@LaunchedEffect
        active.messages.collect { message ->
            scene.messages.add(0, "${message.target}/${message.method}: ${message.payload}")
            while (scene.messages.size > 4) scene.messages.removeAt(scene.messages.lastIndex)
        }
    }

    DemoSurfacePage(
        title = "Bevy game engine",
        onBack = onBack,
        sheetExpanded = sheetExpanded,
        onSheetExpandedChange = { sheetExpanded = it },
        peekHeight = BevyPeekHeight,
        surface = {
            if (bevyInstalled && controller != null) {
                BevyViewport(controller = controller)
            } else {
                ScenePlaceholder(engine = engine)
            }
        },
    ) {
        if (bevyInstalled && controller != null) {
            BevySheetControls(controller = controller, scene = scene)
        }
        EngineSwitch(session = session)
        EngineSummaryRow(
            session = session,
            engine = engine,
            controller = controller,
        )
    }
}

/**
 * The engine choices, in the sheet.
 *
 * One Weft runtime installs one engine, so the rows are cards the visitor taps to rebuild the
 * runtime; the pill says which one the runtime holds now.
 */
@Composable
private fun EngineSwitch(session: DemoSession) {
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
    }
}

/**
 * The line the collapsed sheet shows: which engine the runtime holds and what the scene is doing.
 *
 * It is the sheet's last block on purpose - a collapsed v1 sheet shows the bottom of its content, so
 * the line a reader gets before dragging is the one written last.
 */
@Composable
private fun EngineSummaryRow(
    session: DemoSession,
    engine: WeftGameEngine?,
    controller: WeftGameController?,
) {
    val state = controller?.state?.collectAsState()?.value
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            WeftText(
                text = engine?.displayName ?: session.gameEngine.label,
                role = WeftTextRole.Label,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            WeftText(
                text = when {
                    state == null -> "no scene running · install Bevy to run it"
                    else -> "scene ${state.label()} · drag up for the controls"
                },
                role = WeftTextRole.Caption,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        DemoPill(
            label = state?.label() ?: "off",
            tone = when (state) {
                null -> DemoTone.Neutral
                WeftGameState.Running -> DemoTone.Success
                is WeftGameState.Error -> DemoTone.Error
                else -> DemoTone.Notice
            },
        )
    }
}

/**
 * What the surface shows before Bevy is installed.
 *
 * It fills the page like the scene it stands in for, so installing the engine replaces a surface with
 * a surface instead of reflowing the screen.
 */
@Composable
private fun ScenePlaceholder(engine: WeftGameEngine?) {
    WeftSurface(
        modifier = Modifier.fillMaxSize(),
        shape = LocalWeftTheme.current.shapes.large,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WeftText("The scene fills this screen", role = WeftTextRole.Label)
            Spacer(Modifier.height(4.dp))
            WeftText(
                text = "With ${engine?.displayName ?: "no engine"} installed this surface runs the " +
                    "Bevy scene. Install Bevy from the sheet below to run it.",
                role = WeftTextRole.Caption,
            )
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

/** SPEED, COLOR and PING plus the scene's state and message log, in the sheet. */
@Composable
private fun BevySheetControls(
    controller: WeftGameController,
    scene: BevySceneState,
) {
    val state by controller.state.collectAsState()
    val theme = LocalWeftTheme.current

    WeftText(
        text = "The cube is drawn by Bevy through wgpu; these controls send the three messages the " +
            "scene answers.",
        role = WeftTextRole.Caption,
    )
    BevyRuntimeRow()
    DemoChipRow(
        label = "SPEED",
        options = SpeedOptions,
        selected = scene.speed,
        optionLabel = { speedLabel(it) },
        onSelect = { option ->
            scene.speed = option
            controller.sendMessage("scene", "setSpeed", option.toString())
        },
    )

    Spacer(Modifier.height(2.dp))
    DemoSwatchRow(
        label = "COLOR",
        options = ColorOptions,
        selected = scene.color,
        swatchColor = { hex -> Color(0xFF000000L or hex.removePrefix("#").toLong(16)) },
        onSelect = { hex ->
            scene.color = hex
            controller.sendMessage("scene", "setColor", hex)
        },
        swatchLabel = { hex -> "colour $hex" },
    )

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
    DemoValueRow("state", state.label())
    DemoValueRow("last message", scene.messages.firstOrNull() ?: "—")

    if (scene.messages.size > 1) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            scene.messages.drop(1).forEach { message ->
                WeftText(message, role = WeftTextRole.Caption)
            }
        }
    }

    val error = (state as? WeftGameState.Error)?.message
    if (error != null) {
        WeftText(error, role = WeftTextRole.Caption, color = theme.colors.error)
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
