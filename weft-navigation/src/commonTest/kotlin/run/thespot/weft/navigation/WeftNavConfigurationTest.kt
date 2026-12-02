package run.thespot.weft.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** `weftNavConfiguration`: feature entries contribute the polymorphic route serializers. */
class WeftNavConfigurationTest {
    @Test
    fun routeClassesFromEveryEntryAreRegistered() {
        val configuration = weftNavConfiguration(
            listOf(
                FakeEntry(routes = listOf(weftNavRoute<TestRoute>())),
                FakeEntry(routes = listOf(weftNavRoute<SecondTestRoute>())),
            ),
        )

        val module = configuration.serializersModule
        assertTrue(module.getPolymorphic(NavKey::class, TestRoute("first")) != null)
        assertTrue(module.getPolymorphic(NavKey::class, SecondTestRoute(1)) != null)
    }

    @Test
    fun duplicateRouteClassesAreRegisteredOnce() {
        val configuration = weftNavConfiguration(
            listOf(
                FakeEntry(routes = listOf(weftNavRoute<TestRoute>())),
                FakeEntry(routes = listOf(weftNavRoute<TestRoute>())),
            ),
        )

        assertTrue(configuration.serializersModule.getPolymorphic(NavKey::class, TestRoute("first")) != null)
    }

    @Test
    fun anEmptyEntryListIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            weftNavConfiguration(emptyList())
        }
    }

    @Test
    fun anEntryWithoutRoutesIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            weftNavConfiguration(listOf(FakeEntry(routes = emptyList())))
        }
    }
}

private class FakeEntry(
    override val routes: List<WeftNavRoute<out NavKey>>,
) : WeftNavEntry {
    override fun install(scope: EntryProviderScope<NavKey>): Unit = Unit
}

@kotlinx.serialization.Serializable
private data class SecondTestRoute(val id: Int) : NavKey
