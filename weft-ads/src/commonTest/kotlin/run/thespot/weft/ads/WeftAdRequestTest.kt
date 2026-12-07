package run.thespot.weft.ads

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WeftAdRequestTest {
    @Test
    fun rejectsBlankAdUnitId() {
        assertFailsWith<IllegalArgumentException> { WeftAdRequest(adUnitId = "   ") }
    }

    @Test
    fun rejectsBlankKeywords() {
        assertFailsWith<IllegalArgumentException> {
            WeftAdRequest(adUnitId = "ca-app-pub-1/2", keywords = listOf("coffee", " "))
        }
    }

    @Test
    fun rejectsBlankContentUrl() {
        assertFailsWith<IllegalArgumentException> {
            WeftAdRequest(adUnitId = "ca-app-pub-1/2", contentUrl = "")
        }
    }

    @Test
    fun keepsTheRequestedSize() {
        val request = WeftAdRequest(adUnitId = "ca-app-pub-1/2", size = WeftAdSize.MediumRectangle)
        assertEquals(WeftAdSize.MediumRectangle, request.size)
        assertEquals(250, request.size.heightDp)
        assertEquals(300, request.size.widthDp)
    }

    @Test
    fun defaultSizeIsTheStandardBanner() {
        val request = WeftAdRequest(adUnitId = "ca-app-pub-1/2")
        assertEquals(WeftAdSize.Banner, request.size)
        assertEquals(50, request.size.heightDp)
    }

    @Test
    fun testUnitIdsAreGoogleSamplePlacements() {
        val ids = listOf(
            WeftAdTestUnitIds.AndroidBanner,
            WeftAdTestUnitIds.AndroidInterstitial,
            WeftAdTestUnitIds.AndroidRewarded,
            WeftAdTestUnitIds.IosBanner,
            WeftAdTestUnitIds.IosInterstitial,
            WeftAdTestUnitIds.IosRewarded,
        )
        ids.forEach { id ->
            assertTrue(id.startsWith("ca-app-pub-3940256099942544/"), id)
        }
        assertEquals(ids.size, ids.toSet().size, "sample unit IDs must be distinct")
    }
}
