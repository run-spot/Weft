package run.thespot.weft.demo.feature.platform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGameState
import run.thespot.weft.core.game.WeftGameView
import run.thespot.weft.core.game.rememberWeftGameController
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.live.LiveActivityPlugin
import run.thespot.weft.login.LoginPlugin
import run.thespot.weft.push.PushPlugin

/**
 * The platform capability tour.
 *
 * Login, push and live activity are contracts that need credentials or a platform provider before
 * they can be installed, so this page reports whether each one is present in the running app and
 * what it needs. The Unity game engine is installed without a Unity build, so it demonstrates the
 * contract end to end: a controller, its state, and an honest `Unsupported` surface.
 */
@Composable
internal fun PlatformDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val weft = LocalWeft.current
    val login: LoginPlugin? = weft.getOrNull<LoginPlugin>()
    val push: PushPlugin? = weft.getOrNull<PushPlugin>()
    val live: LiveActivityPlugin? = weft.getOrNull<LiveActivityPlugin>()
    val gameEngine: WeftGameEngine? = weft.getOrNull<WeftGameEngine>()

    DemoPage(
        title = "Platform capabilities",
        subtitle = "Contracts that need credentials or a platform provider, plus the game engine contract.",
        onBack = onBack,
    ) {
        DemoCard(title = "Installed capabilities") {
            DemoValueRow("weft-login", login?.let { "installed" } ?: "not installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("weft-push", push?.let { "installed" } ?: "not installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("weft-live", live?.let { "installed (${it.availability().name})" } ?: "not installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("weft-game-unity", gameEngine?.displayName ?: "not installed")
        }

        DemoCard(
            title = "Login",
            caption = "weft-login is a Supabase Auth PKCE client.",
            details = "It needs a project URL, a publishable key and a redirect URI, and its tokens need " +
                "platform-protected storage.",
        ) {
            WeftText(
                text = if (login == null) {
                    "Not installed in this demo: the page does not ship a Supabase project. Install WeftLogin with supabaseUrl, publishableKey and redirectUri in the app runtime to exercise the OAuth flow."
                } else {
                    "Installed. Session state: ${login.session.value?.user?.id ?: "signed out"}."
                },
                role = WeftTextRole.Body,
            )
            Spacer(Modifier.height(10.dp))
            WeftButton(
                text = "Resolve LoginPlugin",
                onClick = {
                    session.snackbar.show(
                        if (login == null) "LoginPlugin is not installed" else "LoginPlugin resolved",
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
        }

        DemoCard(
            title = "Push",
            caption = "weft-push presents local notifications without a provider.",
            details = "Remote delivery through Firebase Cloud Messaging needs a Google services " +
                "configuration.",
        ) {
            WeftText(
                text = if (push == null) {
                    "Not installed in this demo. Install LocalPush for local notifications, or FirebasePush to register an installation and receive provider push."
                } else {
                    "Installed. Registration id: ${push.registrationId.value?.value ?: "not registered"}. " +
                        "The Push entry asks for notification permission and posts a local notification."
                },
                role = WeftTextRole.Body,
            )
        }

        DemoCard(
            title = "Live activity",
            caption = "weft-live needs a platform provider: an Android foreground activity host or the iOS Live Activity bridge.",
        ) {
            WeftText(
                text = if (live == null) {
                    "Not installed in this demo: WeftLive refuses to prepare without a LiveActivityPlatform, so the runtime stays free of a half-configured provider."
                } else {
                    "Installed. Availability: ${live.availability().name}."
                },
                role = WeftTextRole.Body,
            )
        }

        DemoCard(title = "Game engine") {
            if (gameEngine == null) {
                WeftText(
                    "Install UnityGame or BevyGame in the app runtime to render the game surface. The " +
                        "Bevy page in this demo switches between both leaves.",
                    role = WeftTextRole.Body,
                )
            } else {
                val controller = rememberWeftGameController()
                val state by controller.state.collectAsState()
                var lastAction by remember { mutableStateOf("-") }

                WeftText("${gameEngine.displayName} · ${gameEngine.id}", role = WeftTextRole.Label)
                Spacer(Modifier.height(6.dp))
                DemoValueRow("state", state.describe())
                Spacer(Modifier.height(6.dp))
                DemoValueRow("last action", lastAction)
                Spacer(Modifier.height(12.dp))

                WeftGameView(
                    controller = controller,
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeftButton(
                        text = "Pause",
                        onClick = {
                            lastAction = runCatching { controller.pause() }.fold(
                                onSuccess = { "pause requested" },
                                onFailure = { it.message ?: "pause failed" },
                            )
                        },
                        modifier = Modifier.weight(1f),
                        variant = WeftButtonVariant.Secondary,
                    )
                    WeftButton(
                        text = "Resume",
                        onClick = {
                            lastAction = runCatching { controller.resume() }.fold(
                                onSuccess = { "resume requested" },
                                onFailure = { it.message ?: "resume failed" },
                            )
                        },
                        modifier = Modifier.weight(1f),
                        variant = WeftButtonVariant.Secondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                WeftButton(
                    text = "Send a bridge message",
                    onClick = {
                        val result = runCatching {
                            controller.sendMessage(
                                target = "GameController",
                                method = "SetScore",
                                payload = "1200",
                            )
                        }
                        lastAction = result.fold(
                            onSuccess = { "message queued" },
                            onFailure = { it.message ?: "message failed" },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    variant = WeftButtonVariant.Secondary,
                )
                Spacer(Modifier.height(10.dp))
                DemoPill(
                    label = when (state) {
                        WeftGameState.Running -> "Running"
                        WeftGameState.Paused -> "Paused"
                        is WeftGameState.Unsupported -> "Unsupported on this target"
                        is WeftGameState.Error -> "Error"
                        WeftGameState.Initializing -> "Initializing"
                        is WeftGameState.Loading -> "Loading"
                    },
                    tone = when (state) {
                        WeftGameState.Running -> DemoTone.Success
                        is WeftGameState.Error -> DemoTone.Error
                        else -> DemoTone.Neutral
                    },
                )
            }
        }
    }
}

private fun WeftGameState.describe(): String = when (this) {
    WeftGameState.Initializing -> "initializing"
    is WeftGameState.Loading -> "loading ${progress?.let { "${(it * 100).toInt()}%" } ?: ""}".trim()
    WeftGameState.Running -> "running"
    WeftGameState.Paused -> "paused"
    is WeftGameState.Error -> "error · $message"
    is WeftGameState.Unsupported -> "unsupported · $reason"
}

@Preview
@Composable
private fun PlatformDemoScreenPreview() {
    DemoPreview {
        PlatformDemoScreen(session = remember { DemoSession() }, onBack = {})
    }
}
