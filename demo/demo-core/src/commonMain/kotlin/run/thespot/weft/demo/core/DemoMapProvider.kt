package run.thespot.weft.demo.core

import run.thespot.weft.core.WeftConfig
import run.thespot.weft.map.kakaomap.KakaoMap
import run.thespot.weft.map.navermap.NaverMap

/**
 * The map providers the demo can install, one per published leaf.
 *
 * A Weft runtime accepts exactly one map provider, so the app installs [DemoSession.mapProvider]'s
 * [installer] with the key the map page collected and rebuilds the runtime when the choice
 * changes - the same shape the design-system and game-engine switches use. The installer takes the
 * key as a parameter because the two leaves configure different key names.
 */
public enum class DemoMapProvider(
    /** Leaf identifier, matching the provider leaf's artifact name. */
    public val id: String,
    /** Label shown in the switcher and the catalog. */
    public val label: String,
    /** One-line description shown in the switcher. */
    public val note: String,
    /** Placeholder of the key field the provider needs. */
    public val keyPlaceholder: String,
    /** Installation applied to the app's `Weft` configuration for [key]. */
    public val installer: WeftConfig.(key: String) -> Unit,
) {
    Kakao(
        id = "kakao",
        label = "Kakao Maps",
        note = "Kakao Vector Map through the MapPlugin contract; needs a native app key from the Kakao Developers console.",
        keyPlaceholder = "Kakao native app key",
        installer = { key ->
            install(KakaoMap) {
                nativeAppKey = key
            }
        },
    ),
    Naver(
        id = "naver",
        label = "NAVER Maps",
        note = "NAVER Map SDK through the same contract; needs an NCP key ID registered for the app package.",
        keyPlaceholder = "NAVER NCP key ID",
        installer = { key ->
            install(NaverMap) {
                ncpKeyId = key
            }
        },
    ),
    ;

    public companion object {
        /** The choice with [id], or `null` when no leaf uses it. */
        public fun fromId(id: String): DemoMapProvider? = entries.firstOrNull { it.id == id }
    }
}
