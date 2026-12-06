package run.thespot.weft.demo.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
        setContent { WeftDemoApp() }
    }
}
