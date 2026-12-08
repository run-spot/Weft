package run.thespot.weft.demo.feature.ads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.ads.WeftAdBanner
import run.thespot.weft.ads.WeftAdEvent
import run.thespot.weft.ads.WeftAdLoadState
import run.thespot.weft.ads.WeftAdPhase
import run.thespot.weft.ads.WeftAdRequest
import run.thespot.weft.ads.WeftAdSize
import run.thespot.weft.ads.WeftFullScreenAdController
import run.thespot.weft.ads.WeftFullScreenAdState
import run.thespot.weft.ads.rememberWeftAdBannerState
import run.thespot.weft.ads.rememberWeftInterstitialAdController
import run.thespot.weft.ads.rememberWeftRewardedAdController
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftStateView
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoChipRow
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow

/**
 * The ads tour.
 *
 * Every placement is filled with Google's documented sample ad units, so the page shows real AdMob
 * behaviour - a filled banner, a full-screen ad lifecycle, a reward - without an account of its own.
 * The page says what a real app supplies instead: the AdMob application ID in the manifest or
 * `Info.plist`, and one ad unit ID per placement.
 */
@Composable
internal fun AdsDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val events = remember { mutableStateListOf<String>() }
    val record: (WeftAdEvent) -> Unit = { event ->
        events.add(0, event.describe())
        while (events.size > EventLogLimit) events.removeAt(events.lastIndex)
    }

    var bannerSize by remember { mutableStateOf(WeftAdSize.Banner) }
    val bannerRequest = remember(bannerSize) {
        WeftAdRequest(adUnitId = demoBannerAdUnitId, size = bannerSize)
    }
    val bannerState = rememberWeftAdBannerState(bannerRequest)
    val loadState by bannerState.loadState.collectAsState()

    val interstitial = rememberWeftInterstitialAdController(
        request = remember { WeftAdRequest(adUnitId = demoInterstitialAdUnitId) },
        onEvent = record,
    )
    val interstitialState by interstitial.state.collectAsState()

    val rewarded = rememberWeftRewardedAdController(
        request = remember { WeftAdRequest(adUnitId = demoRewardedAdUnitId) },
        onEvent = record,
    )
    val rewardedState by rewarded.state.collectAsState()

    LaunchedEffect(rewarded) {
        rewarded.rewards.collect { reward ->
            session.snackbar.show("Rewarded ${reward.amount} ${reward.type}")
        }
    }

    DemoPage(
        title = "Ads",
        subtitle = "weft-ads fills AdMob banner, interstitial and rewarded placements with Google's test units.",
        onBack = onBack,
    ) {
        DemoCard(
            title = "Ad configuration",
            caption = "The demo ships no AdMob account: every placement below requests one of Google's " +
                "published sample ad units, which always return a test ad.",
            details = "A real app installs its own AdMob application ID (Android manifest meta-data, iOS " +
                "Info.plist) and requests its own unit IDs.",
        ) {
            DemoValueRow("ad network", "Google Mobile Ads")
            Spacer(Modifier.height(6.dp))
            // An ad unit id is a value a reviewer copies into the vendor console, so the three rows
            // are selectable as one block instead of ellipsized and untouchable.
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DemoValueRow("banner unit", demoBannerAdUnitId)
                    DemoValueRow("interstitial unit", demoInterstitialAdUnitId)
                    DemoValueRow("rewarded unit", demoRewardedAdUnitId)
                }
            }
        }

        DemoCard(
            title = "Banner",
            caption = "WeftAdBanner keeps the requested footprint while the network answers.",
        ) {
            DemoValueRow("load state", loadState.describe())
            Spacer(Modifier.height(10.dp))
            // The preview sits above the sizes: a bigger format then grows the card downwards
            // instead of pushing the control that chose it off the screen.
            WeftAdBanner(
                state = bannerState,
                modifier = Modifier.fillMaxWidth(),
                onEvent = record,
            )
            Spacer(Modifier.height(10.dp))
            DemoChipRow(
                label = "banner size",
                options = WeftAdSize.entries,
                selected = bannerSize,
                optionLabel = { it.name },
                onSelect = { bannerSize = it },
            )
            Spacer(Modifier.height(8.dp))
            DemoPill(
                label = when (val state = loadState) {
                    WeftAdLoadState.Idle -> "Idle"
                    WeftAdLoadState.Loading -> "Loading"
                    WeftAdLoadState.Loaded -> "Loaded"
                    is WeftAdLoadState.Failed -> "Failed · ${state.failure.reason.name}"
                },
                tone = when (loadState) {
                    WeftAdLoadState.Loaded -> DemoTone.Success
                    is WeftAdLoadState.Failed -> DemoTone.Error
                    else -> DemoTone.Neutral
                },
            )
        }

        DemoCard(
            title = "Interstitial",
            caption = "A full-screen ad is consumed by one presentation: load, show, then load again.",
        ) {
            FullScreenAdControls(
                controller = interstitial,
                state = interstitialState,
                loadLabel = "Load interstitial",
                showLabel = "Show interstitial",
            )
        }

        DemoCard(
            title = "Rewarded",
            caption = "The reward arrives on the controller's rewards flow, only after the user earns it.",
        ) {
            FullScreenAdControls(
                controller = rewarded,
                state = rewardedState,
                loadLabel = "Load rewarded ad",
                showLabel = "Show rewarded ad",
            )
            Spacer(Modifier.height(8.dp))
            DemoValueRow(
                label = "last reward",
                value = rewardedState.lastReward
                    ?.let { "${it.amount} ${it.type}" }
                    ?: "none yet",
            )
        }

        DemoCard(
            title = "Event log",
            caption = "Events are for analytics.",
            details = "A screen renders state, not events, because an event can be missed while the app " +
                "is in the background.",
        ) {
            if (events.isEmpty()) {
                // An empty log is what the card is, not a line inside it: the state view says what
                // to do about it and carries the same command the load button does, so a reader who
                // scrolls here does not have to find the button above.
                WeftStateView(
                    title = "No ad event yet",
                    body = "Loading a full-screen placement is what an event log gets first.",
                    actionLabel = "Load interstitial",
                    onAction = { interstitial.load() },
                )
            } else {
                events.forEach { line ->
                    WeftText(line, role = WeftTextRole.Caption)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun FullScreenAdControls(
    controller: WeftFullScreenAdController,
    state: WeftFullScreenAdState,
    loadLabel: String,
    showLabel: String,
) {
    // A load is the one step here that takes a round trip to the network, so it is the one place the
    // page can report progress: the button says what is happening and stops taking taps, and its
    // full width keeps the card from moving while the label changes.
    val loading = state.phase == WeftAdPhase.Loading
    DemoValueRow("phase", state.phase.name)
    Spacer(Modifier.height(6.dp))
    DemoValueRow(
        label = "failure",
        value = state.failure?.let { "${it.reason.name} · ${it.message}" } ?: "none",
    )
    Spacer(Modifier.height(10.dp))
    WeftButton(
        text = if (loading) "Loading…" else loadLabel,
        onClick = { controller.load() },
        modifier = Modifier.fillMaxWidth(),
        enabled = !loading,
        variant = WeftButtonVariant.Secondary,
    )
    Spacer(Modifier.height(8.dp))
    WeftButton(
        text = showLabel,
        onClick = { controller.show() },
        modifier = Modifier.fillMaxWidth(),
        variant = WeftButtonVariant.Primary,
    )
    Spacer(Modifier.height(8.dp))
    DemoPill(
        label = if (state.phase == WeftAdPhase.Ready) "Ready to show" else state.phase.name,
        tone = when (state.phase) {
            WeftAdPhase.Ready -> DemoTone.Success
            WeftAdPhase.Failed -> DemoTone.Error
            WeftAdPhase.Showing -> DemoTone.Notice
            else -> DemoTone.Neutral
        },
    )
}

/** How many ad events the log card keeps. */
private const val EventLogLimit = 8

private fun WeftAdLoadState.describe(): String = when (this) {
    WeftAdLoadState.Idle -> "idle"
    WeftAdLoadState.Loading -> "loading"
    WeftAdLoadState.Loaded -> "loaded"
    is WeftAdLoadState.Failed -> "failed · ${failure.reason.name} · ${failure.message}"
}

private fun WeftAdEvent.describe(): String = when (this) {
    is WeftAdEvent.Loaded -> "loaded"
    is WeftAdEvent.Failed -> "failed · ${failure.reason.name} · ${failure.message}"
    is WeftAdEvent.Impression -> "impression"
    is WeftAdEvent.Clicked -> "clicked"
    is WeftAdEvent.Opened -> "opened"
    is WeftAdEvent.Closed -> "closed"
    is WeftAdEvent.Rewarded -> "rewarded · ${reward.amount} ${reward.type}"
}

@Preview
@Composable
private fun AdsDemoScreenPreview() {
    DemoPreview {
        AdsDemoScreen(session = remember { DemoSession() }, onBack = {})
    }
}
