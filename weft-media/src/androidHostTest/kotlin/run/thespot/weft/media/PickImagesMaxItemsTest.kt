package run.thespot.weft.media

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins how a multi-select request meets the device's photo-picker limit.
 *
 * `PickMultipleVisualMedia` refuses a count above `MediaStore.getPickImagesMaxLimit()` when it
 * builds the picker intent, and the old launcher passed `maxSelection` through untouched, so the
 * contract's own message about a framework call reached the app as the failure text
 * (`MEDIA-AND-02`). The launcher now caps the count with [weftPickImagesMaxItems] before the
 * contract sees it; these cases pin that cap without needing a device or the framework.
 */
class PickImagesMaxItemsTest {
    @Test
    fun aCountBelowTheLimitIsKept() {
        assertEquals(3, weftPickImagesMaxItems(requested = 3, systemLimit = 100))
    }

    @Test
    fun aCountAboveTheLimitIsCappedToIt() {
        assertEquals(100, weftPickImagesMaxItems(requested = 500, systemLimit = 100))
    }

    @Test
    fun aCountExactlyAtTheLimitIsKept() {
        assertEquals(100, weftPickImagesMaxItems(requested = 100, systemLimit = 100))
    }

    @Test
    fun aSingleSelectionStaysSingle() {
        assertEquals(1, weftPickImagesMaxItems(requested = 1, systemLimit = 100))
    }

    @Test
    fun aPlatformWithoutALimitKeepsTheRequest() {
        assertEquals(500, weftPickImagesMaxItems(requested = 500, systemLimit = null))
    }

    @Test
    fun aLimitOfOneSelectsOneImage() {
        assertEquals(1, weftPickImagesMaxItems(requested = 5, systemLimit = 1))
    }
}
