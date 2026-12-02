package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** A route shared by the navigation module tests. */
@Serializable
internal data class TestRoute(val id: String) : NavKey
