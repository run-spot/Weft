package run.thespot.weft.analytics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class CompositeAnalyticsTest {
    private class RecordingAdapter(
        override val name: String,
        private val failOnTrack: Boolean = false,
        override val providesSink: Boolean = true,
    ) : WeftAnalyticsAdapter {
        val events: MutableList<WeftAnalyticsEvent> = mutableListOf()
        val screens: MutableList<WeftAnalyticsScreen> = mutableListOf()
        val identities: MutableList<WeftAnalyticsIdentity?> = mutableListOf()
        val properties: MutableList<Map<String, WeftAnalyticsValue>> = mutableListOf()
        var closed: Boolean = false
        var flushed: Int = 0

        override fun accept(event: WeftAnalyticsEvent): WeftAnalyticsEvent? = event

        override fun track(event: WeftAnalyticsEvent) {
            if (failOnTrack) throw IllegalStateException("provider is unreachable")
            events += event
        }

        override fun screen(screen: WeftAnalyticsScreen) {
            screens += screen
        }

        override fun identify(identity: WeftAnalyticsIdentity?) {
            identities += identity
        }

        override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
            this.properties += properties
        }

        override suspend fun flush() {
            flushed += 1
        }

        override fun close() {
            closed = true
        }
    }

    private class RecordingCrashAdapter(override val name: String) : WeftCrashAdapter {
        val errors: MutableList<WeftAnalyticsError> = mutableListOf()
        val keys: MutableList<Map<String, String>> = mutableListOf()
        val breadcrumbs: MutableList<String> = mutableListOf()

        override fun record(error: WeftAnalyticsError) {
            errors += error
        }

        override fun setKeys(keys: Map<String, String>) {
            this.keys += keys
        }

        override fun breadcrumb(message: String, category: String?) {
            breadcrumbs += message
        }

        override fun flush(): Unit = Unit
    }

    private fun event(name: String): WeftAnalyticsEvent = WeftAnalyticsEvent(name)

    @Test
    fun aPluginWithNoAdapterReportsOff() {
        val plugin = CompositeAnalytics(adapters = emptyList())

        assertEquals(WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.NoAdapter), plugin.status.value)
    }

    @Test
    fun aNoSinkAdapterReportsUnavailable() {
        val plugin = CompositeAnalytics(
            adapters = listOf(NoSinkAnalyticsAdapter("desktop")),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        assertEquals(WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.Unavailable), plugin.status.value)
    }

    @Test
    fun unknownConsentBuffersThenReplaysInOrder() {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(adapters = listOf(adapter))

        plugin.track(event("first"))
        plugin.track(event("second"))

        assertEquals(WeftAnalyticsStatus.Buffering(2), plugin.status.value)
        assertEquals(emptyList(), adapter.events)

        plugin.setConsent(WeftAnalyticsConsent.Granted)

        assertEquals(listOf("first", "second"), adapter.events.map { it.name })
        assertEquals(WeftAnalyticsStatus.Ready(listOf("a")), plugin.status.value)
    }

    @Test
    fun grantedConsentDeliversImmediately() {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(
            adapters = listOf(adapter),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.track(event("tapped"))
        plugin.screen(WeftAnalyticsScreen("home"))
        plugin.identify(WeftAnalyticsIdentity("user-1"))

        assertEquals(listOf("tapped"), adapter.events.map { it.name })
        assertEquals(listOf("home"), adapter.screens.map { it.name })
        assertEquals(listOf("user-1"), adapter.identities.map { it?.userId })
    }

    @Test
    fun deniedConsentDiscardsTheBufferAndClosesAdapters() {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(adapters = listOf(adapter))

        plugin.track(event("buffered"))
        plugin.setConsent(WeftAnalyticsConsent.Denied)

        assertEquals(emptyList(), adapter.events)
        assertTrue(adapter.closed)
        assertEquals(WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.ConsentDenied), plugin.status.value)

        plugin.track(event("after_denial"))

        assertEquals(emptyList(), adapter.events)
    }

    @Test
    fun theBufferDropsItsOldestEntryPastTheLimit() {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(adapters = listOf(adapter), bufferLimit = 2)

        plugin.track(event("first"))
        plugin.track(event("second"))
        plugin.track(event("third"))

        assertEquals(WeftAnalyticsStatus.Buffering(2), plugin.status.value)

        plugin.setConsent(WeftAnalyticsConsent.Granted)

        assertEquals(listOf("second", "third"), adapter.events.map { it.name })
    }

    @Test
    fun aZeroLimitBufferDeliversNothingBeforeConsent() {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(adapters = listOf(adapter), bufferLimit = 0)

        plugin.track(event("dropped"))
        plugin.setConsent(WeftAnalyticsConsent.Granted)

        assertEquals(emptyList(), adapter.events)
    }

    @Test
    fun oneAdapterFailureDoesNotStopTheOthers() {
        val broken = RecordingAdapter("broken", failOnTrack = true)
        val working = RecordingAdapter("working")
        val plugin = CompositeAnalytics(
            adapters = listOf(broken, working),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.track(event("tapped"))

        assertEquals(listOf("tapped"), working.events.map { it.name })
        val status = assertIs<WeftAnalyticsStatus.Degraded>(plugin.status.value)
        assertEquals(listOf("working"), status.ready)
        assertEquals(listOf("broken"), status.failed)
    }

    @Test
    fun aRuleViolationIsReportedAndTheEventStillShips() = runTest {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(
            adapters = listOf(adapter),
            initialConsent = WeftAnalyticsConsent.Granted,
        )
        val issues = mutableListOf<WeftAnalyticsIssue>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            plugin.issues.collect { issue -> issues += issue }
        }

        plugin.track(
            WeftAnalyticsEvent("long_text", mapOf("label" to WeftAnalyticsValue.Text("x".repeat(150)))),
        )

        assertEquals(1, adapter.events.size)
        val violation = assertIs<WeftAnalyticsIssue.RuleViolation>(issues.single())
        assertEquals(WeftAnalyticsRule.ParameterValue, violation.rule)
    }

    @Test
    fun aRejectedEventIsNotDelivered() = runTest {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(
            adapters = listOf(adapter),
            initialConsent = WeftAnalyticsConsent.Granted,
        )
        val issues = mutableListOf<WeftAnalyticsIssue>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            plugin.issues.collect { issue -> issues += issue }
        }

        plugin.track(WeftAnalyticsEvent("firebase_custom"))

        assertEquals(emptyList(), adapter.events)
        assertIs<WeftAnalyticsIssue.RuleViolation>(issues.single())
    }

    @Test
    fun anErrorGoesToTheCrashAdapterWhenOneIsInstalled() {
        val events = RecordingAdapter("a")
        val crash = RecordingCrashAdapter("crash")
        val plugin = CompositeAnalytics(
            adapters = listOf(events),
            crashAdapters = listOf(crash),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.record(WeftAnalyticsError(WeftAnalyticsErrorKind.NonFatal, "boom", "exploded"))
        plugin.setCrashKeys(mapOf("screen" to "home"))
        plugin.breadcrumb("opened")

        assertEquals(1, crash.errors.size)
        assertEquals("boom", crash.errors.single().name)
        assertEquals(mapOf("screen" to "home"), crash.keys.single())
        assertEquals(listOf("opened"), crash.breadcrumbs)
        assertEquals(emptyList(), events.events)
    }

    @Test
    fun anErrorBecomesTheNonFatalEventWhenNoCrashAdapterIsInstalled() {
        val events = RecordingAdapter("a")
        val plugin = CompositeAnalytics(
            adapters = listOf(events),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.record(WeftAnalyticsError(WeftAnalyticsErrorKind.NonFatal, "boom", "exploded"))

        assertEquals(NON_FATAL_EVENT_NAME, events.events.single().name)
        assertEquals(
            WeftAnalyticsValue.Text("boom"),
            events.events.single().parameters["name"],
        )
    }

    @Test
    fun closingThePluginDropsLaterCalls() {
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(
            adapters = listOf(adapter),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.close()
        plugin.track(event("after_close"))

        assertEquals(emptyList(), adapter.events)
        assertTrue(adapter.closed)
        assertEquals(WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.Closed), plugin.status.value)
    }

    @Test
    fun flushReachesEveryAdapter() = runTest {
        val adapter = RecordingAdapter("a")
        val crash = RecordingCrashAdapter("crash")
        val plugin = CompositeAnalytics(
            adapters = listOf(adapter),
            crashAdapters = listOf(crash),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.flush()

        assertEquals(1, adapter.flushed)
    }

    @Test
    fun anAdapterThatFiltersAnEventSkipsOnlyItself() {
        val filtering = object : WeftAnalyticsAdapter {
            override val name: String = "filtering"
            override fun accept(event: WeftAnalyticsEvent): WeftAnalyticsEvent? =
                if (event.name == "hidden") null else event
            override fun track(event: WeftAnalyticsEvent): Unit = Unit
            override fun screen(screen: WeftAnalyticsScreen): Unit = Unit
            override fun identify(identity: WeftAnalyticsIdentity?): Unit = Unit
            override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>): Unit = Unit
            override suspend fun flush(): Unit = Unit
            override fun close(): Unit = Unit
        }
        val adapter = RecordingAdapter("a")
        val plugin = CompositeAnalytics(
            adapters = listOf(filtering, adapter),
            initialConsent = WeftAnalyticsConsent.Granted,
        )

        plugin.track(event("hidden"))

        assertEquals(listOf("hidden"), adapter.events.map { it.name })
    }
}
