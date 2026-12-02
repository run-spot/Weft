package run.thespot.weft.demo

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
public data object OverviewRoute : NavKey

@Serializable
public data object MapRoute : NavKey

@Serializable
public data object LoginRoute : NavKey

@Serializable
public data object PushRoute : NavKey
