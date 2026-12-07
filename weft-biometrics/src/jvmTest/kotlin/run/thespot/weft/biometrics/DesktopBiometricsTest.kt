package run.thespot.weft.biometrics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class DesktopBiometricsTest {
    @Test
    fun desktopReportsNoBiometricPrompt() = runTest {
        val plugin = desktopBiometricsPlugin()
        val capability = plugin.capability()
        assertEquals(BiometricAvailability.Unsupported, capability.availability)
        assertFalse(capability.isAvailable)
    }

    @Test
    fun desktopAuthenticationFailsHonestly() = runTest {
        val result = desktopBiometricsPlugin()
            .authenticate(BiometricPromptRequest(title = "Unlock"))
        assertTrue(result is BiometricResult.Failed)
        assertEquals(
            BiometricFailureReason.Unsupported,
            (result as BiometricResult.Failed).failure.reason,
        )
    }

    @Test
    fun desktopDefaultStoreKeepsValuesForTheProcessOnly() = runTest {
        val plugin = desktopBiometricsPlugin()
        assertFalse(plugin.secureStore.isPersistent)
        plugin.secureStore.put("token", byteArrayOf(7, 8))
        assertEquals(7, plugin.secureStore.get("token")!![0])
    }

    @Test
    fun anAppSuppliedStoreIsUsedAsGiven() = runTest {
        val store = InMemorySecureStore("host-keychain")
        val plugin = desktopBiometricsPlugin(secureStore = store)
        assertEquals("host-keychain", plugin.secureStore.name)
    }

    @Test
    fun pluginPreparationRejectsABlankStoreName() {
        assertFailsWith<IllegalArgumentException> {
            Biometrics.prepare { secureStoreName = " " }
        }
    }

    @Test
    fun pluginPreparationBuildsTheDesktopRuntime() = runTest {
        val plugin = Biometrics.prepare { secureStoreName = "vault" }
        assertEquals("vault", plugin.secureStore.name)
        assertEquals(
            BiometricAvailability.Unsupported,
            plugin.capability().availability,
        )
    }
}
