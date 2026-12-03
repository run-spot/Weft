package run.thespot.weft.demo

import org.koin.core.annotation.Single
import run.thespot.weft.navigation.WeftNavController

/** The controller every demo feature receives through Koin. */
@Single(binds = [WeftNavController::class])
public class DemoNavigator : WeftNavController()
