package run.thespot.weft.biometrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class BiometricPromptRequestTest {
    @Test
    fun titleIsRequired() {
        assertFailsWith<IllegalArgumentException> { BiometricPromptRequest(title = " ") }
    }

    @Test
    fun optionalCopyCannotBeBlank() {
        assertFailsWith<IllegalArgumentException> {
            BiometricPromptRequest(title = "Unlock", subtitle = "")
        }
        assertFailsWith<IllegalArgumentException> {
            BiometricPromptRequest(title = "Unlock", description = "  ")
        }
        assertFailsWith<IllegalArgumentException> {
            BiometricPromptRequest(title = "Unlock", cancelLabel = "")
        }
    }

    @Test
    fun safeDefaultsAskForBiometricsOnly() {
        val request = BiometricPromptRequest(title = "Unlock your vault")
        assertNull(request.subtitle)
        assertNull(request.description)
        assertNull(request.cancelLabel)
        assertFalse(request.allowDeviceCredential)
        assertFalse(request.confirmationRequired)
    }

    @Test
    fun appleReasonJoinsTheNonBlankParts() {
        val request = BiometricPromptRequest(
            title = "Unlock your vault",
            subtitle = "Only you can open it",
            description = "Confirm it is you.",
        )
        assertEquals(
            "Unlock your vault Only you can open it Confirm it is you.",
            request.localizedReason(),
        )
    }

    @Test
    fun appleReasonAcceptsATitleOnly() {
        assertEquals(
            "Unlock",
            BiometricPromptRequest(title = "Unlock").localizedReason(),
        )
    }
}
