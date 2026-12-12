package run.thespot.weft.gradle.analysis

/**
 * Maps the capability artifact declarations shipped by Weft library modules to the plugin type
 * each artifact installs. This table mirrors the capability artifacts shipped by the Weft library
 * modules; `scripts/weft.py` keeps the same table and must be updated with it.
 */
internal object CapabilityRegistry {
    /** Capability artifact simple name -> Weft plugin type simple name it installs. */
    val artifactPlugins: Map<String, String> = mapOf(
        "GpsWeftContribution" to "GpsPlugin", "GpsKoinModule" to "GpsPlugin",
        "BluetoothWeftContribution" to "BluetoothPlugin", "BluetoothKoinModule" to "BluetoothPlugin",
        "WeftLiveWeftContribution" to "LiveActivityPlugin", "WeftLiveKoinModule" to "LiveActivityPlugin",
        "KakaoMapWeftContribution" to "MapPlugin", "KakaoMapKoinModule" to "MapPlugin",
        "NaverMapWeftContribution" to "MapPlugin",
        "SupabaseLoginWeftContribution" to "LoginPlugin", "SupabaseLoginKoinModule" to "LoginPlugin",
        "FirebasePushWeftContribution" to "PushPlugin", "FirebasePushKoinModule" to "PushPlugin",
        "WeftAnalyticsWeftContribution" to "AnalyticsPlugin", "WeftAnalyticsKoinModule" to "AnalyticsPlugin",
        "MontageDesignSystemWeftContribution" to "WeftDesignSystem", "MontageDesignSystemKoinModule" to "WeftDesignSystem",
        "Material3DesignSystemWeftContribution" to "WeftDesignSystem", "Material3DesignSystemKoinModule" to "WeftDesignSystem",
        "MiuixDesignSystemWeftContribution" to "WeftDesignSystem", "MiuixDesignSystemKoinModule" to "WeftDesignSystem",
        "UnityGameWeftContribution" to "WeftGameEngine", "UnityGameKoinModule" to "WeftGameEngine",
        "SystemAudioWeftContribution" to "WeftAudioEngine", "SystemAudioKoinModule" to "WeftAudioEngine",
    )

    const val DESIGN_SYSTEM_TYPE = "WeftDesignSystem"

    fun pluginType(artifact: String): String? = artifactPlugins[artifact]
}
