package run.thespot.weft.map.kakaomap

import run.thespot.weft.core.map.MapMarkerIcon
import kotlin.test.Test
import kotlin.test.assertEquals

class KakaoMapRetainedResourceRegistryTest {
    @Test
    fun releasesStylesForSequentialUniqueMarkerIcons() {
        val releasedStyles = mutableListOf<String>()
        var nextStyleId = 0
        val registry = KakaoMapRetainedResourceRegistry<MapMarkerIcon, String>(
            create = { "style-${nextStyleId++}" },
            release = { releasedStyle -> releasedStyles.add(releasedStyle) },
        )

        repeat(200) { index ->
            val icon = MapMarkerIcon(byteArrayOf(index.toByte(), (index shr 8).toByte()))
            assertEquals("style-$index", registry.getOrCreate(icon))
            registry.retainOnly(setOf(icon))
        }

        assertEquals((0 until 199).map { "style-$it" }, releasedStyles)
        val firstIcon = MapMarkerIcon(byteArrayOf(0, 0))
        assertEquals("style-200", registry.getOrCreate(firstIcon))
    }
}
