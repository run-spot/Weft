package run.thespot.weft.analytics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class InMemoryAnalyticsTest {
    @Test
    fun itRecordsWhatThePluginDelivers() = runTest {
        val memory = InMemoryAnalytics()
        val plugin = CompositeAnalytics(
            adapters = listOf(memory),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.track(WeftAnalyticsEvent("share_tapped", mapOf("kind" to WeftAnalyticsValue.of("record"))))
        plugin.screen(WeftAnalyticsScreen("home", "HomeScreen"))
        plugin.identify(WeftAnalyticsIdentity("user-1", mapOf("plan" to WeftAnalyticsValue.of("free"))))
        plugin.setUserProperties(mapOf("locale" to WeftAnalyticsValue.of("ko")))

        val recorded = memory.awaitEvent("share_tapped")
        assertEquals(WeftAnalyticsValue.Text("record"), recorded.parameters["kind"])
        assertEquals(listOf("home"), memory.screens.value.map { it.name })
        assertEquals("user-1", memory.identity.value?.userId)
        assertEquals(WeftAnalyticsValue.Text("ko"), memory.userProperties.value["locale"])
    }

    @Test
    fun theRingBufferKeepsTheNewestEntries() {
        val memory = InMemoryAnalytics(limit = 3)

        repeat(5) { index -> memory.track(WeftAnalyticsEvent("event_$index")) }

        assertEquals(listOf("event_2", "event_3", "event_4"), memory.recorded.map { it.name })
    }

    @Test
    fun clearForgetsEverything() {
        val memory = InMemoryAnalytics()
        memory.track(WeftAnalyticsEvent("one"))
        memory.identify(WeftAnalyticsIdentity("user-1"))

        memory.clear()

        assertEquals(emptyList(), memory.recorded)
        assertNull(memory.identity.value)
    }

    @Test
    fun aNoSinkAdapterCountsWhatItRefuses() {
        val adapter = NoSinkAnalyticsAdapter("desktop")

        adapter.track(WeftAnalyticsEvent("one"))
        adapter.screen(WeftAnalyticsScreen("home"))

        assertEquals(2, adapter.dropped.value)
        assertEquals(false, adapter.providesSink)
    }

    @Test
    fun theConsoleAdapterAcceptsTheContract() {
        val adapter = ConsoleAnalytics()

        adapter.track(WeftAnalyticsEvent("one", mapOf("key" to WeftAnalyticsValue.of("secret"))))
        adapter.setUserProperties(mapOf("plan" to WeftAnalyticsValue.of("free")))

        assertEquals("console", adapter.name)
    }
}
