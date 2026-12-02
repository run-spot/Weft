package run.thespot.weft.navigation

import androidx.navigation3.ui.defaultPredictivePopTransitionSpec

/** Returns Navigation 3's native predictive-pop transition used on Apple platforms. */
public actual fun weftPlatformPredictivePopTransitionSpec(): WeftPredictivePopTransitionSpec =
    defaultPredictivePopTransitionSpec()
