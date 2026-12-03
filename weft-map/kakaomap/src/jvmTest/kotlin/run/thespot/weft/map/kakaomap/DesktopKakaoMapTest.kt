package run.thespot.weft.map.kakaomap

import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DesktopKakaoMapTest {
    @Test
    fun reportsTypedUnavailableExceptionMentioningDesktopAndWeb() {
        val error = kakaoMapPlatformUnavailable()

        assertIs<KakaoMapException>(error)
        val message = requireNotNull(error.message)
        assertTrue(message.contains("Desktop"), "Expected Desktop in message: $message")
        assertTrue(message.contains("Web"), "Expected Web in message: $message")
    }
}
