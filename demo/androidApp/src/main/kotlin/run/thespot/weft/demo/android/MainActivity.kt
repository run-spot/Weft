package run.thespot.weft.demo.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import run.thespot.weft.bluetooth.initializeWeftBluetooth
import run.thespot.weft.demo.WeftDemoApp
import run.thespot.weft.sensor.gps.initializeWeftGps

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The sensor adapters need the application context before they can observe the platform
        // services; the demo installs both capabilities in its runtime.
        initializeWeftGps(this)
        initializeWeftBluetooth(this)
        setContent { WeftDemoApp() }
    }
}
