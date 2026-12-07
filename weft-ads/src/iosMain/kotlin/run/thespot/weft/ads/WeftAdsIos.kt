@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.ads

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSError
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import swiftPMImport.run.thespot.weft.weft.ads.GADMobileAds
import swiftPMImport.run.thespot.weft.weft.ads.GADRequest

/** Whether [initializeWeftAds] already started the SDK in this process. */
private var weftAdsStarted: Boolean = false

/**
 * Starts the Google Mobile Ads SDK for this process.
 *
 * Call it once from the iOS app bootstrap. Consent (UMP) must be settled before this call when the
 * app targets the EEA, the UK, or Switzerland; the module does not run a consent form on the app's
 * behalf.
 *
 * The app also declares its AdMob application ID in `Info.plist`:
 *
 * ```xml
 * <key>GADApplicationIdentifier</key>
 * <string>$(ADMOB_APP_ID)</string>
 * ```
 *
 * Neither the application ID nor an ad unit ID is written into this library.
 */
public fun initializeWeftAds() {
    if (weftAdsStarted) return
    weftAdsStarted = true
    GADMobileAds.sharedInstance().startWithCompletionHandler(null)
}

/** The view controller that can present a full-screen ad, when the app has an active window. */
internal fun currentWeftRootViewController(): UIViewController? =
    UIApplication.sharedApplication.keyWindow?.rootViewController

/** Builds the SDK request for one placement. */
internal fun WeftAdRequest.toGADRequest(): GADRequest = GADRequest().apply {
    keywords = this@toGADRequest.keywords
    contentURL = this@toGADRequest.contentUrl
}

/** Normalizes a Google Mobile Ads error into a Weft failure. */
internal fun NSError.toWeftAdFailure(messagePrefix: String): WeftAdFailure = WeftAdFailure(
    reason = weftAdFailureReasonFor(code.toInt()),
    message = "$messagePrefix: ${localizedDescription}",
    code = code.toInt(),
)
