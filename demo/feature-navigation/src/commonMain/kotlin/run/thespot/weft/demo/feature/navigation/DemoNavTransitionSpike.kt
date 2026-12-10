package run.thespot.weft.demo.feature.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import run.thespot.weft.navigation.WeftNavMotion

/**
 * The transition spike's two switches.
 *
 * They live app-wide rather than in one screen because the host that renders the motion is the app's,
 * while the screen that changes it is this feature's. A build made for the recording session starts
 * at [WeftNavMotion.PlatformDefault] with the bar signal off, which is exactly what ships today.
 */
public object DemoNavTransitionSpike {
    /** The motion the host uses between scenes. */
    public var motion: WeftNavMotion by mutableStateOf(WeftNavMotion.PlatformDefault)

    /** Whether a scene's bar is told it is leaving, so an iOS 26 glass bar fades with its scene. */
    public var barLeavesWithScene: Boolean by mutableStateOf(false)
}
