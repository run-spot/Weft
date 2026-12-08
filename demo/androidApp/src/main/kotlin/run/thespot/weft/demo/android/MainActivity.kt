package run.thespot.weft.demo.android

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import run.thespot.weft.ads.initializeWeftAds
import run.thespot.weft.biometrics.attachWeftBiometricsActivity
import run.thespot.weft.biometrics.detachWeftBiometricsActivity
import run.thespot.weft.biometrics.initializeWeftBiometrics
import run.thespot.weft.billing.attachWeftBillingActivity
import run.thespot.weft.billing.detachWeftBillingActivity
import run.thespot.weft.billing.initializeWeftBilling
import run.thespot.weft.bluetooth.initializeWeftBluetooth
import run.thespot.weft.demo.WeftDemoApp
import run.thespot.weft.push.WeftPushAndroid
import run.thespot.weft.sensor.gps.initializeWeftGps

/**
 * The demo's only Activity.
 *
 * It is a `FragmentActivity` because `BiometricPrompt` takes one: `weft-biometrics` accepts no
 * other host. A `FragmentActivity` is a `ComponentActivity`, so `setContent`, the theme, and the
 * activity-result contracts the photo picker and the camera register behave exactly as before.
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The sensor adapters need the application context before they can observe the platform
        // services, and the local push runtime needs it to present a notification; the demo installs
        // both capabilities in its runtime.
        initializeWeftGps(this)
        initializeWeftBluetooth(this)
        WeftPushAndroid.initialize(this)
        // Ads and billing are UI surfaces with app-supplied configuration rather than installed
        // capabilities: the Ads SDK starts once, and Play Billing keeps the application context.
        initializeWeftAds(this)
        initializeWeftBilling(this)
        // The biometric runtime keeps the application context for capability reads and the secure
        // store; the Activity that prompts is attached around the visible lifetime below.
        initializeWeftBiometrics(this)
        setContent { WeftDemoApp() }
    }

    // A Play purchase sheet and a biometric prompt need a foreground Activity; both modules hold
    // it weakly, so the attachment ends with the visible lifetime instead of pinning it.
    override fun onStart() {
        super.onStart()
        attachWeftBillingActivity(this)
        attachWeftBiometricsActivity(this)
    }

    override fun onStop() {
        detachWeftBiometricsActivity(this)
        detachWeftBillingActivity(this)
        super.onStop()
    }
}
