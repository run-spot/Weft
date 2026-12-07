package run.thespot.weft.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

@Composable
internal actual fun rememberWeftPlatformInterstitialAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftFullScreenAdController {
    val context = LocalContext.current
    val latestOnEvent by rememberUpdatedState(onEvent)
    return remember(request, context) {
        AndroidInterstitialAdController(
            context = context,
            request = request,
            onEvent = { latestOnEvent(it) },
        )
    }
}

@Composable
internal actual fun rememberWeftPlatformRewardedAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftRewardedAdController {
    val context = LocalContext.current
    val latestOnEvent by rememberUpdatedState(onEvent)
    return remember(request, context) {
        AndroidRewardedAdController(
            context = context,
            request = request,
            onEvent = { latestOnEvent(it) },
        )
    }
}

/** Interstitial controller backed by `InterstitialAd.load` and `InterstitialAd.show(activity)`. */
private class AndroidInterstitialAdController(
    private val context: android.content.Context,
    private val request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
) : WeftFullScreenAdController {
    private val session: WeftFullScreenAdSession = WeftFullScreenAdSession(
        adUnitId = request.adUnitId,
        onEvent = onEvent,
    )
    private val contentCallback: FullScreenContentCallback = object : FullScreenContentCallback() {
        override fun onAdShowedFullScreenContent() {
            session.markImpression()
        }

        override fun onAdClicked() {
            session.markClicked()
        }

        override fun onAdDismissedFullScreenContent() {
            ad = null
            session.markDismissed()
        }

        override fun onAdFailedToShowFullScreenContent(error: AdError) {
            ad = null
            session.markFailed(error.toWeftAdFailure())
        }
    }

    private var ad: InterstitialAd? = null
    private var loading = false

    override val state: StateFlow<WeftFullScreenAdState> = session.state

    override fun load() {
        if (loading) return
        loading = true
        session.markLoading()
        InterstitialAd.load(
            context,
            request.adUnitId,
            AdRequest.Builder().apply {
                request.keywords.forEach { keyword -> addKeyword(keyword) }
            }.build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loadedAd: InterstitialAd) {
                    loading = false
                    loadedAd.fullScreenContentCallback = contentCallback
                    ad = loadedAd
                    session.markReady()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                    session.markFailed(error.toWeftAdFailure())
                }
            },
        )
    }

    override fun show() {
        val loadedAd = ad
        if (loadedAd == null) {
            session.markShowing()
            return
        }
        val activity = context.findWeftAdActivity()
        if (activity == null) {
            session.markFailed(
                WeftAdFailure(
                    reason = WeftAdFailureReason.PlatformFailure,
                    message = "An Activity is required to show an interstitial ad.",
                ),
            )
            return
        }
        session.markShowing()
        loadedAd.show(activity)
    }

    override fun dispose() {
        ad?.fullScreenContentCallback = null
        ad = null
        loading = false
    }
}

/**
 * Rewarded controller backed by `RewardedAd.load` and `RewardedAd.show(activity, listener)`.
 *
 * The reward is reported exactly when the SDK invokes the earn listener, so a dismissed ad with no
 * reward leaves [WeftFullScreenAdState.lastReward] untouched.
 */
private class AndroidRewardedAdController(
    private val context: android.content.Context,
    private val request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
) : WeftRewardedAdController {
    private val session: WeftFullScreenAdSession = WeftFullScreenAdSession(
        adUnitId = request.adUnitId,
        onEvent = onEvent,
    )
    private val contentCallback: FullScreenContentCallback = object : FullScreenContentCallback() {
        override fun onAdShowedFullScreenContent() {
            session.markImpression()
        }

        override fun onAdClicked() {
            session.markClicked()
        }

        override fun onAdDismissedFullScreenContent() {
            ad = null
            session.markDismissed()
        }

        override fun onAdFailedToShowFullScreenContent(error: AdError) {
            ad = null
            session.markFailed(error.toWeftAdFailure())
        }
    }

    private var ad: RewardedAd? = null
    private var loading = false

    override val state: StateFlow<WeftFullScreenAdState> = session.state
    override val rewards: Flow<WeftAdReward> = session.rewards

    override fun load() {
        if (loading) return
        loading = true
        session.markLoading()
        RewardedAd.load(
            context,
            request.adUnitId,
            AdRequest.Builder().apply {
                request.keywords.forEach { keyword -> addKeyword(keyword) }
            }.build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(loadedAd: RewardedAd) {
                    loading = false
                    loadedAd.fullScreenContentCallback = contentCallback
                    ad = loadedAd
                    session.markReady()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                    session.markFailed(error.toWeftAdFailure())
                }
            },
        )
    }

    override fun show() {
        val loadedAd = ad
        if (loadedAd == null) {
            session.markShowing()
            return
        }
        val activity = context.findWeftAdActivity()
        if (activity == null) {
            session.markFailed(
                WeftAdFailure(
                    reason = WeftAdFailureReason.PlatformFailure,
                    message = "An Activity is required to show a rewarded ad.",
                ),
            )
            return
        }
        session.markShowing()
        loadedAd.show(activity) { rewardItem ->
            session.markReward(
                WeftAdReward(
                    type = rewardItem.type,
                    amount = rewardItem.amount.toDouble(),
                ),
            )
        }
    }

    override fun dispose() {
        ad?.fullScreenContentCallback = null
        ad = null
        loading = false
    }
}
