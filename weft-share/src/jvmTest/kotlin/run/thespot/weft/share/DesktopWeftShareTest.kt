package run.thespot.weft.share

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopWeftShareTest {
    @Test
    fun theFirstLinkArgumentIsAdopted() {
        val args = arrayOf("/usr/bin/weft-demo", "weft://record/42", "weft://record/43")

        assertEquals("weft://record/42", WeftDeepLinkDesktop.linkFrom(args))
    }

    @Test
    fun aUniversalLinkArgumentIsAdopted() {
        assertEquals(
            "https://weft.runthespot.com/record/42",
            WeftDeepLinkDesktop.linkFrom(arrayOf("https://weft.runthespot.com/record/42")),
        )
    }

    @Test
    fun aWindowsPathIsNotAScheme() {
        assertFalse(WeftDeepLinkDesktop.isLinkArgument("C:\\Users\\easte\\weft.exe"))
        assertFalse(WeftDeepLinkDesktop.isLinkArgument("C:/Users/easte/weft.exe"))
    }

    @Test
    fun aFlagOrAnEmptyArgumentIsIgnored() {
        assertNull(WeftDeepLinkDesktop.linkFrom(arrayOf("--open", "", "  ")))
        assertFalse(WeftDeepLinkDesktop.isLinkArgument("--weft://record/42"))
    }

    @Test
    fun aPlainWordArgumentIsIgnored() {
        assertNull(WeftDeepLinkDesktop.linkFrom(arrayOf("weft-demo", "record/42")))
        assertFalse(WeftDeepLinkDesktop.isLinkArgument("record/42"))
    }

    @Test
    fun aFileAwareDesktopShareCannotCarryFiles() {
        val session = WeftShareSession()
        val received = mutableListOf<WeftShareResult>()
        val launcher = DesktopWeftShareLauncher(session, received::add)

        launcher.share(
            WeftShareRequest(
                WeftShareContent.File(WeftShareFile("a.bin", "application/octet-stream", byteArrayOf(1))),
            ),
        )

        assertEquals(WeftShareCapability.ClipboardOnly, launcher.capability)
        val result = received.single()
        assertTrue(result is WeftShareResult.Unavailable)
        assertEquals(WeftShareFailureReason.Unsupported, result.failure.reason)
    }

    @Test
    fun aBlankDesktopTextFailsBeforeTheClipboard() {
        val session = WeftShareSession()
        val received = mutableListOf<WeftShareResult>()
        val launcher = DesktopWeftShareLauncher(session, received::add)

        launcher.share(WeftShareRequest(WeftShareContent.Text("   ")))

        val result = received.single()
        assertTrue(result is WeftShareResult.Failed)
        assertEquals(WeftShareFailureReason.EmptyContent, result.failure.reason)
    }
}
