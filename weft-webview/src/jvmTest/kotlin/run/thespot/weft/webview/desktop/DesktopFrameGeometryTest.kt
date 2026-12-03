package run.thespot.weft.webview.desktop

import org.junit.Test
import run.thespot.weft.webview.WeftWebErrorCategory
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Geometry of the native view inside the Compose window.
 *
 * The macOS engine computes the AppKit frame from AWT values instead of asking AppKit for a struct,
 * so the arithmetic is a pure function and is verified here without a window server.
 */
class DesktopFrameGeometryTest {
    @Test
    fun aComponentThatFillsTheWindowStartsAtTheWindowsBottomLeft() {
        val frame = desktopFrame(
            windowX = 100,
            windowY = 200,
            windowHeight = 400,
            screenHeight = 1080,
            componentX = 100,
            componentY = 200,
            componentWidth = 640,
            componentHeight = 400,
        )
        assertEquals(0.0, frame.x)
        assertEquals(0.0, frame.y)
        assertEquals(640.0, frame.width)
        assertEquals(400.0, frame.height)
    }

    @Test
    fun aComponentBelowTheTopLeftCornerMovesDownInDesktopCoordinates() {
        // Window at screen y=100 (top), 500 tall, on a 1000 point screen: its bottom is at 400 in
        // AppKit coordinates. A 100 point tall component 50 points from the window top has its
        // AppKit bottom at 400 - 50 = 350.
        val frame = desktopFrame(
            windowX = 20,
            windowY = 100,
            windowHeight = 500,
            screenHeight = 1000,
            componentX = 32,
            componentY = 150,
            componentWidth = 300,
            componentHeight = 100,
        )
        assertEquals(12.0, frame.x)
        assertEquals(350.0, frame.y)
    }

    @Test
    fun aComponentAtTheWindowsBottomHasAFrameStartingAtZero() {
        val frame = desktopFrame(
            windowX = 0,
            windowY = 0,
            windowHeight = 300,
            screenHeight = 900,
            componentX = 0,
            componentY = 200,
            componentWidth = 100,
            componentHeight = 100,
        )
        assertEquals(0.0, frame.y)
    }

    @Test
    fun theEngineTableCoversEverySupportedDesktop() {
        val platforms = listOf("Mac OS X", "Windows 11", "Linux").map { name ->
            JvmWebViewEngines.forHost(name).platform
        }
        assertEquals(listOf("desktop-wkwebview", "desktop-webview2", "desktop-webkitgtk"), platforms)
        // An unknown host still gets an engine object that reports itself as unavailable.
        assertEquals("desktop-unsupported", JvmWebViewEngines.forHost("Plan 9").platform)
    }

    @Test
    fun errorCategoriesAreDistinctEnoughToBranchOn() {
        val categories = WeftWebErrorCategory.entries
        assertTrue(categories.contains(WeftWebErrorCategory.Timeout))
        assertTrue(categories.size >= 5)
    }
}
