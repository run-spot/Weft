package run.thespot.weft.map.navermap

import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DesktopNaverMapTest {
    @Test
    fun reportsMissingNcpKeyIdForDesktopAndWeb() {
        val error = naverMapMissingNcpKeyId()

        assertIs<NaverMapException>(error)
        val message = requireNotNull(error.message)
        assertTrue(message.contains("ncpKeyId"), "Expected ncpKeyId in message: $message")
        assertTrue(message.contains("Desktop"), "Expected Desktop in message: $message")
        assertTrue(message.contains("Web"), "Expected Web in message: $message")
    }
}
