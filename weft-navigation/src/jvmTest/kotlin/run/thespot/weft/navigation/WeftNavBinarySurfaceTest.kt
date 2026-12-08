package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pins the JVM surface of `WeftNavController` and the interceptor types.
 *
 * The repository has no binary-compatibility-validator, so these reflection checks are the only
 * automatic guard that the one-argument operations and the no-argument constructor keep the
 * signatures existing callers (and subclasses such as `demo`'s `DemoNavigator`) compile against.
 */
class WeftNavBinarySurfaceTest {
    @Test
    fun theOneArgumentOperationsKeepTheirSignatures() {
        val type = WeftNavController::class.java
        type.getDeclaredMethod("push", NavKey::class.java)
        type.getDeclaredMethod("replaceAll", NavKey::class.java)
        type.getDeclaredMethod("replaceCurrent", NavKey::class.java)
        assertEquals(Boolean::class.javaPrimitiveType, type.getDeclaredMethod("pop").returnType)
    }

    @Test
    fun theOriginOverloadsExist() {
        val type = WeftNavController::class.java
        listOf("push", "replaceAll", "replaceCurrent").forEach { name ->
            type.getDeclaredMethod(name, NavKey::class.java, WeftNavOrigin::class.java)
        }
    }

    @Test
    fun subclassesStillUseTheNoArgumentConstructor() {
        val type = WeftNavController::class.java
        type.getDeclaredConstructor()
        type.getDeclaredConstructor(List::class.java)
        assertTrue(DemoStyleNavigator::class.java.superclass == WeftNavController::class.java)
    }

    @Test
    fun lastRefusalIsReadableAsTheSealedType() {
        val controller = WeftNavController()
        val getter = WeftNavController::class.java.getMethod("getLastRefusal")
        assertEquals(WeftNavRefusal::class.java, getter.returnType)
        assertEquals(null, getter.invoke(controller))
    }
}

/** A stand-in for `demo`'s `DemoNavigator : WeftNavController()` — the documented subclass pattern. */
private class DemoStyleNavigator : WeftNavController()
