package run.thespot.weft.media

import kotlin.test.Test
import kotlin.test.assertFailsWith

class WeftMediaRequestTest {
    @Test
    fun aPickerRequestDefaultsToASingleImage() {
        val request = WeftPhotoPickerRequest()

        check(request.maxSelection == 1) {
            "expected a single selection, was ${request.maxSelection}"
        }
        check(request.transform == WeftImageTransform()) {
            "expected the default transform, was ${request.transform}"
        }
    }

    @Test
    fun aPickerRequestRejectsAnImpossibleSelectionCount() {
        assertFailsWith<IllegalArgumentException> { WeftPhotoPickerRequest(maxSelection = 0) }
        assertFailsWith<IllegalArgumentException> { WeftPhotoPickerRequest(maxSelection = -3) }
    }

    @Test
    fun aCameraRequestCarriesTheTransform() {
        val transform = WeftImageTransform(maxDimensionPx = 1280, format = WeftImageFormat.WebP)

        val request = WeftCameraRequest(transform = transform)

        check(request.transform == transform) { "expected the supplied transform" }
    }

    @Test
    fun aBlankFailureMessageIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            WeftMediaFailure(reason = WeftMediaFailureReason.PlatformFailure, message = " ")
        }
    }
}
