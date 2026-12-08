package run.thespot.weft.analytics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WeftAnalyticsPluginTest {
    @Test
    fun anInstallationWithoutAdaptersIsANoOp() {
        val plugin = WeftAnalytics.prepare { }

        assertEquals(NoOpAnalytics, plugin)
        assertEquals(WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.NoAdapter), plugin.status.value)
    }

    @Test
    fun anInstallationWithAnAdapterBuildsTheComposite() {
        val memory = InMemoryAnalytics()

        val plugin = WeftAnalytics.prepare {
            adapters = listOf(memory)
            consent = WeftAnalyticsConsent.Granted
        }

        assertIs<CompositeAnalytics>(plugin)
        plugin.track(WeftAnalyticsEvent("tapped"))
        assertEquals(listOf("tapped"), memory.recorded.map { it.name })
    }

    @Test
    fun theInstallationKeepsTheConfiguredConsent() {
        val plugin = WeftAnalytics.prepare { adapters = listOf(InMemoryAnalytics()) }

        assertEquals(WeftAnalyticsStatus.Buffering(0), plugin.status.value)
    }

    @Test
    fun aNegativeBufferLimitIsRejectedAtInstallation() {
        assertFailsWith<IllegalArgumentException> {
            WeftAnalytics.prepare {
                adapters = listOf(InMemoryAnalytics())
                bufferLimit = -1
            }
        }
    }

    @Test
    fun theCapabilityTypeIsTheAnalyticsContract() {
        assertEquals(AnalyticsPlugin::class, WeftAnalytics.type)
        assertEquals("WeftAnalytics", WeftAnalytics.pluginName)
    }
}

class WeftCrashSentinelTest {
    private class FakeStore(open: Boolean = false) : WeftCrashSentinelStore {
        private var open: Boolean = open
        var openedSessions: Int = 0

        override fun wasSessionOpen(): Boolean = open

        override fun openSession() {
            open = true
            openedSessions += 1
        }

        override fun closeSession() {
            open = false
        }
    }

    private class ErrorRecorder : WeftCrashAdapter {
        override val name: String = "recorder"
        val errors: MutableList<WeftAnalyticsError> = mutableListOf()

        override fun record(error: WeftAnalyticsError) {
            errors += error
        }

        override fun setKeys(keys: Map<String, String>): Unit = Unit

        override fun breadcrumb(message: String, category: String?): Unit = Unit

        override fun flush(): Unit = Unit
    }

    @Test
    fun aCleanPreviousSessionReportsNothing() {
        val recorder = ErrorRecorder()
        val plugin = CompositeAnalytics(
            adapters = listOf(InMemoryAnalytics()),
            crashAdapters = listOf(recorder),
            initialConsent = WeftAnalyticsConsent.Granted,
        )
        val sentinel = WeftCrashSentinel(FakeStore(open = false), plugin)

        assertEquals(false, sentinel.start())
        assertEquals(emptyList(), recorder.errors)
    }

    @Test
    fun anOpenPreviousSessionReportsTheCrashMarker() {
        val recorder = ErrorRecorder()
        val plugin = CompositeAnalytics(
            adapters = listOf(InMemoryAnalytics()),
            crashAdapters = listOf(recorder),
            initialConsent = WeftAnalyticsConsent.Granted,
        )
        val store = FakeStore(open = true)
        val sentinel = WeftCrashSentinel(store, plugin)

        assertTrue(sentinel.start())
        val error = recorder.errors.single()
        assertEquals(WeftAnalyticsErrorKind.PreviousRunCrash, error.kind)
        assertEquals(WeftCrashSentinel.PREVIOUS_RUN_CRASH, error.name)
        assertEquals(1, store.openedSessions)
    }

    @Test
    fun aCleanExitClearsTheMarker() {
        val store = FakeStore(open = true)
        val plugin = CompositeAnalytics(
            adapters = listOf(InMemoryAnalytics()),
            initialConsent = WeftAnalyticsConsent.Granted,
        )
        val sentinel = WeftCrashSentinel(store, plugin)
        sentinel.start()

        sentinel.markCleanExit()

        assertEquals(false, store.wasSessionOpen())
    }

    @Test
    fun aSecondStartAfterACleanExitReportsNothing() {
        val recorder = ErrorRecorder()
        val plugin = CompositeAnalytics(
            adapters = listOf(InMemoryAnalytics()),
            crashAdapters = listOf(recorder),
            initialConsent = WeftAnalyticsConsent.Granted,
        )
        val store = FakeStore()
        WeftCrashSentinel(store, plugin).apply {
            start()
            markCleanExit()
        }

        WeftCrashSentinel(store, plugin).start()

        assertEquals(emptyList(), recorder.errors)
    }
}
