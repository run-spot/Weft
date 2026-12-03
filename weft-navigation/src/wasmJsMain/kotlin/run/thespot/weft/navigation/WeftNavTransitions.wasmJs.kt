package run.thespot.weft.navigation

/** Web has no predictive back gesture, so it uses Weft's default transition. */
public actual fun weftPlatformPredictivePopTransitionSpec(): WeftPredictivePopTransitionSpec =
    WeftNavTransitions.predictivePopSpec
