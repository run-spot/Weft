package run.thespot.weft.demo.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import run.thespot.weft.ads.initializeWeftAds
import run.thespot.weft.billing.attachWeftBillingActivity
import run.thespot.weft.billing.detachWeftBillingActivity
import run.thespot.weft.billing.initializeWeftBilling
import run.thespot.weft.bluetooth.initializeWeftBluetooth
import run.thespot.weft.demo.WeftDemoApp
import run.thespot.weft.push.WeftPushAndroid
import run.thespot.weft.sensor.gps.initializeWeftGps

class MainActivity : ComponentActivity() {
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
        setContent { WeftDemoApp() }
    }

    // A Play purchase sheet needs a foreground Activity; the module holds it weakly, so the
    // attachment ends with the Activity's visible lifetime instead of pinning it.
    override fun onStart() {
        super.onStart()
        attachWeftBillingActivity(this)
    }

    override fun onStop() {
        detachWeftBillingActivity(this)
        super.onStop()
    }
}
