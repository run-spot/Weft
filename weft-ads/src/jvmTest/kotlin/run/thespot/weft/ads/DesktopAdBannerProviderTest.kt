package run.thespot.weft.ads

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DesktopAdBannerProviderTest {
    @Test
    fun theDefaultProviderFillsNothing() {
        assertNull(DesktopAdBannerProvider.None.banner(WeftAdRequest(adUnitId = "ca-app-pub-1/2")))
    }

    @Test
    fun aProviderReturnsTheBannerForTheRequest() {
        val provider = DesktopAdBannerProvider { request ->
            DesktopAdBanner(headline = "House banner", body = request.adUnitId)
        }
        val banner = provider.banner(WeftAdRequest(adUnitId = "ca-app-pub-1/2"))
        assertEquals("House banner", banner?.headline)
        assertEquals("ca-app-pub-1/2", banner?.body)
    }

    @Test
    fun aBannerRequiresContent() {
        assertFailsWith<IllegalArgumentException> {
            DesktopAdBanner(headline = " ", body = "Body")
        }
        assertFailsWith<IllegalArgumentException> {
            DesktopAdBanner(headline = "Headline", body = " ")
        }
    }

    @Test
    fun aClickUrlMustNotBeBlank() {
        assertFailsWith<IllegalArgumentException> {
            DesktopAdBanner(headline = "Headline", body = "Body", clickUrl = "")
        }
    }

    @Test
    fun theUnsupportedControllerReportsWhyItCannotLoad() {
        val events = mutableListOf<WeftAdEvent>()
        val controller = WeftUnsupportedFullScreenAdController("ca-app-pub-1/2") { events += it }

        controller.load()

        assertEquals(WeftAdPhase.Failed, controller.state.value.phase)
        assertEquals(WeftAdFailureReason.Unsupported, controller.state.value.failure?.reason)
        assertEquals(1, events.size)
        assertEquals(WeftAdFailureReason.Unsupported, (events.single() as WeftAdEvent.Failed).failure.reason)
    }

    @Test
    fun theUnsupportedControllerDisposesQuietly() {
        val controller = WeftUnsupportedFullScreenAdController("ca-app-pub-1/2") {}
        controller.dispose()
        controller.dispose()
        assertEquals(WeftAdPhase.Idle, controller.state.value.phase)
    }
}
