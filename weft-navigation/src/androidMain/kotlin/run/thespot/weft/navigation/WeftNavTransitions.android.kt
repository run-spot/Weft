package run.thespot.weft.navigation

/** Returns the swipe-edge-aware predictive-pop transition used on Android. */
public actual fun weftPlatformPredictivePopTransitionSpec(): WeftPredictivePopTransitionSpec =
    WeftNavTransitions.predictivePopSpec
