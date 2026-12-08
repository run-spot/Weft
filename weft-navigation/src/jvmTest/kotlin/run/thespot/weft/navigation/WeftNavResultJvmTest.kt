package run.thespot.weft.navigation

import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Pins the JVM surface of the result API and proves the type check needs no kotlin-reflect.
 *
 * The repository has no binary-compatibility-validator, so these reflection checks are the only
 * automatic guard that the published signatures stay as documented. They also fix the documented
 * subclass pattern (`@Single class AppNavResults : WeftNavResultRegistry()`) in code.
 */
class WeftNavResultJvmTest {
    @Test
    fun theRegistrySignaturesAreStable() {
        val type = WeftNavResultRegistry::class.java

        assertEquals(String::class.java, type.getDeclaredMethod("newToken").returnType)
        assertEquals(
            Boolean::class.javaPrimitiveType,
            type.getDeclaredMethod("deliver", String::class.java, Any::class.java).returnType,
        )
        assertEquals(Void.TYPE, type.getDeclaredMethod("cancel", String::class.java).returnType)
        assertEquals(Void.TYPE, type.getDeclaredMethod("cancelAll").returnType)

        type.getDeclaredMethod(
            "await",
            String::class.java,
            KClass::class.java,
            kotlin.coroutines.Continuation::class.java,
        )
        type.getDeclaredMethod(
            "await",
            String::class.java,
            KClass::class.java,
            Long::class.javaPrimitiveType,
            kotlin.coroutines.Continuation::class.java,
        )
    }

    @Test
    fun popWithResultIsAnExtensionOnTheController() {
        val facade = Class.forName("run.thespot.weft.navigation.WeftNavResultKt")

        val method = facade.getMethod(
            "popWithResult",
            WeftNavController::class.java,
            WeftNavResultRegistry::class.java,
            String::class.java,
            Any::class.java,
        )

        assertEquals(Boolean::class.javaPrimitiveType, method.returnType)
    }

    @Test
    fun theResultVariantsArePublicSubtypes() {
        val root = WeftNavResult::class.java
        assertTrue(root.isInterface)
        listOf(
            WeftNavResult.Value::class.java,
            WeftNavResult.Cancelled::class.java,
            WeftNavResult.TimedOut::class.java,
            WeftNavResult.Failed::class.java,
        ).forEach { variant ->
            assertTrue(root.isAssignableFrom(variant), "${variant.name} must be a WeftNavResult")
            assertTrue(java.lang.reflect.Modifier.isPublic(variant.modifiers))
        }
    }

    @Test
    fun theTypeCheckWorksWithoutKotlinReflect() = runBlocking {
        val registry = WeftNavResultRegistry()
        val token = registry.newToken()
        assertTrue(registry.deliver(token, 42))

        assertEquals(WeftNavResult.Failed("type_mismatch"), registry.await(token, String::class))
    }

    @Test
    fun theDocumentedSubclassPatternCompiles() {
        WeftNavResultRegistry::class.java.getDeclaredConstructor()

        val registry: WeftNavResultRegistry = AppNavResults()
        val token = registry.newToken()
        registry.cancel(token)

        assertTrue(registry is AppNavResults)
        assertEquals(WeftNavResult.Cancelled, runBlocking { registry.await(token, String::class) })
    }
}

/** A stand-in for the documented `@Single class AppNavResults : WeftNavResultRegistry()` pattern. */
private class AppNavResults : WeftNavResultRegistry()
