package run.thespot.weft.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds

/**
 * Starts the Google Mobile Ads SDK for this process.
 *
 * Call it once from `Application.onCreate` or the first screen. Consent (UMP) must be settled
 * before this call when the app targets the EEA, the UK, or Switzerland; the module does not run a
 * consent form on the app's behalf.
 *
 * The app also declares its own AdMob application ID:
 *
 * ```xml
 * <meta-data
 *     android:name="com.google.android.gms.ads.APPLICATION_ID"
 *     android:value="${admobAppId}" />
 * ```
 *
 * Neither the application ID nor an ad unit ID is written into this library.
 */
public fun initializeWeftAds(context: Context) {
    MobileAds.initialize(context) { }
}

/** Maps a Weft banner format to the AdMob Android size. */
internal fun WeftAdSize.toAndroidAdSize(): AdSize = when (this) {
    WeftAdSize.Banner -> AdSize.BANNER
    WeftAdSize.LargeBanner -> AdSize.LARGE_BANNER
    WeftAdSize.MediumRectangle -> AdSize.MEDIUM_RECTANGLE
}

/** Normalizes a Google Mobile Ads load error into a Weft failure. */
internal fun LoadAdError.toWeftAdFailure(): WeftAdFailure = WeftAdFailure(
    reason = weftAdFailureReasonFor(code),
    message = message,
    code = code,
)

/** Normalizes a Google Mobile Ads presentation error into a Weft failure. */
internal fun AdError.toWeftAdFailure(): WeftAdFailure = WeftAdFailure(
    reason = weftAdFailureReasonFor(code),
    message = message,
    code = code,
)

/**
 * The Activity that can host a full-screen ad, walking the context wrappers a Compose tree hands
 * out. A preview or an application-context screen has none, and the controller reports that instead
 * of failing the composition.
 */
internal fun Context.findWeftAdActivity(): Activity? {
    var current: Context = this
    var depth = 0
    while (depth < 20) {
        if (current is Activity) return current
        val wrapper = current as? ContextWrapper ?: return null
        current = wrapper.baseContext
        depth += 1
    }
    return null
}
