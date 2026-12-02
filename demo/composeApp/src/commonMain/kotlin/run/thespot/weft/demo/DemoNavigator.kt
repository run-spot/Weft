package run.thespot.weft.demo

import org.koin.core.annotation.Single
import run.thespot.weft.navigation.WeftNavController

@Single(binds = [WeftNavController::class])
public class DemoNavigator : WeftNavController()
