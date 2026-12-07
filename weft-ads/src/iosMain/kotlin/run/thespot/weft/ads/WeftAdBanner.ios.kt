@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import platform.Foundation.NSError
import platform.darwin.NSObject
import swiftPMImport.run.thespot.weft.weft.ads.GADAdSizeBanner
import swiftPMImport.run.thespot.weft.weft.ads.GADAdSizeLargeBanner
import swiftPMImport.run.thespot.weft.weft.ads.GADAdSizeMediumRectangle
import swiftPMImport.run.thespot.weft.weft.ads.GADBannerView
import swiftPMImport.run.thespot.weft.weft.ads.GADBannerViewDelegateProtocol

/**
 * iOS banner surface backed by a `GADBannerView`.
 *
 * The view is created with the requested format, attached to the nearest root view controller (an
 * interstitial needs one; a banner uses it for click-through), loaded once when it appears, and
 * removed when it leaves the composition.
 */
@Composable
internal actual fun WeftPlatformAdBanner(
    state: WeftAdBannerState,
    modifier: Modifier,
    onEvent: (WeftAdEvent) -> Unit,
) {
    val latestOnEvent by rememberUpdatedState(onEvent)
    val host = remember(state) {
        IosBannerAdHost(state = state) { latestOnEvent(it) }
    }

    UIKitView(
        factory = { host.view },
        modifier = modifier,
        update = { view -> host.updateRequest(view) },
    )

    DisposableEffect(host) {
        host.load()
        onDispose { host.release() }
    }
}

/** Maps a Weft banner format to the AdMob iOS size. */
internal fun WeftAdSize.toGADAdSize(): CValue<swiftPMImport.run.thespot.weft.weft.ads.GADAdSize> =
    when (this) {
        WeftAdSize.Banner -> GADAdSizeBanner.readValue()
        WeftAdSize.LargeBanner -> GADAdSizeLargeBanner.readValue()
        WeftAdSize.MediumRectangle -> GADAdSizeMediumRectangle.readValue()
    }

/** Owns one `GADBannerView` and reports its load lifecycle. */
private class IosBannerAdHost(
    private val state: WeftAdBannerState,
    private val onEvent: (WeftAdEvent) -> Unit,
) {
    private val bannerDelegate = IosBannerAdDelegate(
        onLoaded = {
            state.update(WeftAdLoadState.Loaded)
            onEvent(WeftAdEvent.Loaded(state.request.adUnitId))
        },
        onFailed = { error ->
            val failure = error.toWeftAdFailure("Banner load failed")
            state.update(WeftAdLoadState.Failed(failure))
            onEvent(WeftAdEvent.Failed(state.request.adUnitId, failure))
        },
        onImpression = { onEvent(WeftAdEvent.Impression(state.request.adUnitId)) },
        onClicked = { onEvent(WeftAdEvent.Clicked(state.request.adUnitId)) },
    )

    val view: GADBannerView = GADBannerView(adSize = state.request.size.toGADAdSize()).apply {
        adUnitID = state.request.adUnitId
        rootViewController = currentWeftRootViewController()
        this.delegate = bannerDelegate
    }

    private var loadedRequest: WeftAdRequest? = null
    private var released = false

    fun updateRequest(view: GADBannerView) {
        if (released) return
        if (loadedRequest == state.request) return
        view.rootViewController = currentWeftRootViewController()
        load()
    }

    fun load() {
        if (released) return
        if (loadedRequest == state.request) return
        loadedRequest = state.request
        state.update(WeftAdLoadState.Loading)
        val request = state.request.toGADRequest()
        view.loadRequest(request)
    }

    fun release() {
        if (released) return
        released = true
        view.removeFromSuperview()
    }
}

/** Receives the banner callbacks and forwards them as ordinary Kotlin lambdas. */
private class IosBannerAdDelegate(
    private val onLoaded: () -> Unit,
    private val onFailed: (NSError) -> Unit,
    private val onImpression: () -> Unit,
    private val onClicked: () -> Unit,
) : NSObject(), GADBannerViewDelegateProtocol {
    override fun bannerViewDidReceiveAd(bannerView: GADBannerView) {
        onLoaded()
    }

    override fun bannerView(bannerView: GADBannerView, didFailToReceiveAdWithError: NSError) {
        onFailed(didFailToReceiveAdWithError)
    }

    override fun bannerViewDidRecordImpression(bannerView: GADBannerView) {
        onImpression()
    }

    override fun bannerViewDidRecordClick(bannerView: GADBannerView) {
        onClicked()
    }
}
