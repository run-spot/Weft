package run.thespot.weft.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Android banner surface backed by an AdMob [AdView].
 *
 * The view is created from the composition's context, loaded on first display, and destroyed when
 * it leaves the composition. A screen that leaves and returns therefore requests a fresh banner,
 * which is what AdMob's refresh policy expects.
 */
@Composable
internal actual fun WeftPlatformAdBanner(
    state: WeftAdBannerState,
    modifier: Modifier,
    onEvent: (WeftAdEvent) -> Unit,
) {
    val context = LocalContext.current
    val latestOnEvent by rememberUpdatedState(onEvent)
    val host = remember(state, context) {
        AndroidBannerAdHost(state = state, context = context) { latestOnEvent(it) }
    }

    AndroidView(
        factory = { host.view },
        modifier = modifier,
    )

    DisposableEffect(host) {
        host.load()
        onDispose { host.release() }
    }
}

/** Owns one [AdView] and reports its load lifecycle. */
private class AndroidBannerAdHost(
    private val state: WeftAdBannerState,
    context: android.content.Context,
    private val onEvent: (WeftAdEvent) -> Unit,
) {
    val view: AdView = AdView(context).apply {
        adUnitId = state.request.adUnitId
        setAdSize(state.request.size.toAndroidAdSize())
        adListener = object : AdListener() {
            override fun onAdLoaded() {
                state.update(WeftAdLoadState.Loaded)
                onEvent(WeftAdEvent.Loaded(state.request.adUnitId))
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                val failure = error.toWeftAdFailure()
                state.update(WeftAdLoadState.Failed(failure))
                onEvent(WeftAdEvent.Failed(state.request.adUnitId, failure))
            }

            override fun onAdImpression() {
                onEvent(WeftAdEvent.Impression(state.request.adUnitId))
            }

            override fun onAdClicked() {
                onEvent(WeftAdEvent.Clicked(state.request.adUnitId))
            }

            override fun onAdOpened() {
                onEvent(WeftAdEvent.Opened(state.request.adUnitId))
            }

            override fun onAdClosed() {
                onEvent(WeftAdEvent.Closed(state.request.adUnitId))
            }
        }
    }

    private var released = false

    fun load() {
        if (released) return
        state.update(WeftAdLoadState.Loading)
        view.loadAd(
            AdRequest.Builder().apply {
                state.request.keywords.forEach { keyword -> addKeyword(keyword) }
            }.build(),
        )
    }

    fun release() {
        if (released) return
        released = true
        view.destroy()
    }
}
