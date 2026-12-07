package run.thespot.weft.biometrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BiometricCapabilityTest {
    @Test
    fun availableIsTheOnlyStateThatCanPrompt() {
        assertTrue(BiometricCapability(BiometricAvailability.Available).isAvailable)
        BiometricAvailability.entries
            .filter { it != BiometricAvailability.Available }
            .forEach { availability ->
                assertFalse(
                    BiometricCapability(availability).isAvailable,
                    "$availability must not report a prompt can run",
                )
            }
    }

    @Test
    fun strongBiometricsAreReportedSeparatelyFromAvailability() {
        val strong = BiometricCapability(
            availability = BiometricAvailability.Available,
            strength = BiometricStrength.Strong,
        )
        val weak = BiometricCapability(
            availability = BiometricAvailability.Available,
            strength = BiometricStrength.Weak,
        )
        assertTrue(strong.supportsStrongBiometrics)
        assertFalse(weak.supportsStrongBiometrics)
    }

    @Test
    fun defaultsDescribeAnUnavailableDevice() {
        val capability = BiometricCapability(BiometricAvailability.NoHardware)
        assertTrue(capability.kinds.isEmpty())
        assertEquals(BiometricStrength.None, capability.strength)
        assertFalse(capability.deviceCredentialAvailable)
    }
}
