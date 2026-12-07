@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import platform.Foundation.NSError
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import swiftPMImport.run.thespot.weft.weft.ads.GADAdReward
import swiftPMImport.run.thespot.weft.weft.ads.GADFullScreenContentDelegateProtocol
import swiftPMImport.run.thespot.weft.weft.ads.GADFullScreenPresentingAdProtocol
import swiftPMImport.run.thespot.weft.weft.ads.GADInterstitialAd
import swiftPMImport.run.thespot.weft.weft.ads.GADRewardedAd

@Composable
internal actual fun rememberWeftPlatformInterstitialAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftFullScreenAdController {
    val latestOnEvent by rememberUpdatedState(onEvent)
    return remember(request) {
        IosInterstitialAdController(request = request) { latestOnEvent(it) }
    }
}

@Composable
internal actual fun rememberWeftPlatformRewardedAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftRewardedAdController {
    val latestOnEvent by rememberUpdatedState(onEvent)
    return remember(request) {
        IosRewardedAdController(request = request) { latestOnEvent(it) }
    }
}

/** Interstitial controller backed by `GADInterstitialAd`. */
private class IosInterstitialAdController(
    private val request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
) : WeftFullScreenAdController {
    private val session: WeftFullScreenAdSession = WeftFullScreenAdSession(
        adUnitId = request.adUnitId,
        onEvent = onEvent,
    )
    private val presenter = IosFullScreenContentDelegate(
        onImpression = session::markImpression,
        onClicked = session::markClicked,
        onDismissed = session::markDismissed,
        onFailed = session::markFailed,
    )

    private var ad: GADInterstitialAd? = null
    private var loading = false

    override val state: StateFlow<WeftFullScreenAdState> = session.state

    override fun load() {
        if (loading) return
        loading = true
        session.markLoading()
        GADInterstitialAd.loadWithAdUnitID(
            adUnitID = request.adUnitId,
            request = request.toGADRequest(),
            completionHandler = { loadedAd, error ->
                loading = false
                if (loadedAd != null) {
                    loadedAd.fullScreenContentDelegate = presenter
                    ad = loadedAd
                    session.markReady()
                } else {
                    session.markFailed(
                        error?.toWeftAdFailure("Interstitial load failed")
                            ?: WeftAdFailure(
                                reason = WeftAdFailureReason.PlatformFailure,
                                message = "Interstitial load failed without an error.",
                            ),
                    )
                }
            },
        )
    }

    override fun show() {
        val loadedAd = ad
        val rootViewController = currentWeftRootViewController()
        if (loadedAd == null) {
            session.markShowing()
            return
        }
        if (rootViewController == null) {
            session.markFailed(
                WeftAdFailure(
                    reason = WeftAdFailureReason.PlatformFailure,
                    message = "A root view controller is required to show an interstitial ad.",
                ),
            )
            return
        }
        session.markShowing()
        loadedAd.presentFromRootViewController(rootViewController)
    }

    override fun dispose() {
        ad?.fullScreenContentDelegate = null
        ad = null
        loading = false
    }
}

/** Rewarded controller backed by `GADRewardedAd`. */
private class IosRewardedAdController(
    private val request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
) : WeftRewardedAdController {
    private val session: WeftFullScreenAdSession = WeftFullScreenAdSession(
        adUnitId = request.adUnitId,
        onEvent = onEvent,
    )
    private val presenter = IosFullScreenContentDelegate(
        onImpression = session::markImpression,
        onClicked = session::markClicked,
        onDismissed = session::markDismissed,
        onFailed = session::markFailed,
    )

    private var ad: GADRewardedAd? = null
    private var loading = false

    override val state: StateFlow<WeftFullScreenAdState> = session.state
    override val rewards: Flow<WeftAdReward> = session.rewards

    override fun load() {
        if (loading) return
        loading = true
        session.markLoading()
        GADRewardedAd.loadWithAdUnitID(
            adUnitID = request.adUnitId,
            request = request.toGADRequest(),
            completionHandler = { loadedAd, error ->
                loading = false
                if (loadedAd != null) {
                    loadedAd.fullScreenContentDelegate = presenter
                    ad = loadedAd
                    session.markReady()
                } else {
                    session.markFailed(
                        error?.toWeftAdFailure("Rewarded load failed")
                            ?: WeftAdFailure(
                                reason = WeftAdFailureReason.PlatformFailure,
                                message = "Rewarded load failed without an error.",
                            ),
                    )
                }
            },
        )
    }

    override fun show() {
        val loadedAd = ad
        val rootViewController = currentWeftRootViewController()
        if (loadedAd == null) {
            session.markShowing()
            return
        }
        if (rootViewController == null) {
            session.markFailed(
                WeftAdFailure(
                    reason = WeftAdFailureReason.PlatformFailure,
                    message = "A root view controller is required to show a rewarded ad.",
                ),
            )
            return
        }
        session.markShowing()
        val reward = loadedAd.adReward
        loadedAd.presentFromRootViewController(rootViewController) {
            session.markReward(reward.toWeftAdReward())
        }
    }

    override fun dispose() {
        ad?.fullScreenContentDelegate = null
        ad = null
        loading = false
    }
}

/** The reward the SDK granted for one view. */
internal fun GADAdReward.toWeftAdReward(): WeftAdReward = WeftAdReward(
    type = type,
    amount = amount.doubleValue,
)

/**
 * Receives the full-screen callbacks shared by interstitials and rewarded ads.
 *
 * The ObjC protocol passes the presenting ad back as its first argument; this delegate ignores it
 * because one delegate belongs to exactly one controller.
 */
private class IosFullScreenContentDelegate(
    private val onImpression: () -> Unit,
    private val onClicked: () -> Unit,
    private val onDismissed: () -> Unit,
    private val onFailed: (WeftAdFailure) -> Unit,
) : NSObject(), GADFullScreenContentDelegateProtocol {
    override fun adDidRecordImpression(ad: GADFullScreenPresentingAdProtocol) {
        onImpression()
    }

    override fun adDidRecordClick(ad: GADFullScreenPresentingAdProtocol) {
        onClicked()
    }

    override fun adDidDismissFullScreenContent(ad: GADFullScreenPresentingAdProtocol) {
        onDismissed()
    }

    override fun ad(
        ad: GADFullScreenPresentingAdProtocol,
        didFailToPresentFullScreenContentWithError: NSError,
    ) {
        onFailed(didFailToPresentFullScreenContentWithError.toWeftAdFailure("Ad presentation failed"))
    }
}
