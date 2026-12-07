package run.thespot.weft.biometrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IosBiometricsMappingTest {
    @Test
    fun platformFailureCodesMapToSharedReasons() {
        val expected = mapOf(
            "user_canceled" to BiometricFailureReason.UserCanceled,
            "user_fallback" to BiometricFailureReason.UserFallback,
            "system_canceled" to BiometricFailureReason.SystemCanceled,
            "app_canceled" to BiometricFailureReason.AppCanceled,
            "authentication_failed" to BiometricFailureReason.AuthenticationFailed,
            "locked_out" to BiometricFailureReason.LockedOut,
            "not_enrolled" to BiometricFailureReason.NotEnrolled,
            "no_hardware" to BiometricFailureReason.NoHardware,
            "hardware_unavailable" to BiometricFailureReason.HardwareUnavailable,
            "passcode_not_set" to BiometricFailureReason.PasscodeNotSet,
            "key_invalidated" to BiometricFailureReason.KeyInvalidated,
            "locked" to BiometricFailureReason.StorageFailure,
            "storage_failure" to BiometricFailureReason.StorageFailure,
            "something_new" to BiometricFailureReason.Unknown,
        )
        expected.forEach { (code, reason) ->
            assertEquals(reason, code.toFailureReason(), "code $code")
        }
    }

    @Test
    fun capabilityStringsMapToSharedModels() {
        assertEquals(BiometricAvailability.Available, "available".toAvailability())
        assertEquals(BiometricAvailability.NotEnrolled, "not_enrolled".toAvailability())
        assertEquals(BiometricAvailability.NoHardware, "no_hardware".toAvailability())
        assertEquals(BiometricAvailability.LockedOut, "locked_out".toAvailability())
        assertEquals(BiometricAvailability.PasscodeNotSet, "passcode_not_set".toAvailability())
        assertEquals(BiometricAvailability.Unknown, "future_value".toAvailability())

        assertEquals(BiometricStrength.Strong, "strong".toStrength())
        assertEquals(BiometricStrength.Weak, "weak".toStrength())
        assertEquals(BiometricStrength.None, "none".toStrength())

        assertEquals(BiometricKind.Face, "face".toBiometricKind())
        assertEquals(BiometricKind.Fingerprint, "fingerprint".toBiometricKind())
        assertEquals(BiometricKind.Iris, "iris".toBiometricKind())
        assertNull("ultrasonic".toBiometricKind())
    }

    @Test
    fun hexadecimalValuesRoundTrip() {
        val bytes = byteArrayOf(0x00, 0x7F, 0xFF.toByte())
        assertEquals("007fff", bytes.toHex())
        assertTrue(bytes.contentEquals("007fff".hexToBytes()))
        assertNull("abc".hexToBytes())
        assertNull("zz".hexToBytes())
    }
}
