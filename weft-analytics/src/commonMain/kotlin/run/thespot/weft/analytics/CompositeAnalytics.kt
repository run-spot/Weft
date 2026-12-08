package run.thespot.weft.analytics

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/**
 * The analytics capability with nothing behind it.
 *
 * It is what [WeftAnalytics] installs when the app configured no adapter, and what an app installs
 * deliberately in a build that must not collect (a store-review build, a widget preview). Every
 * method is a no-op and [status] is [WeftAnalyticsStatus.Off] with
 * [WeftAnalyticsOffReason.NoAdapter], so a screen written against [AnalyticsPlugin] compiles and
 * runs unchanged.
 */
public object NoOpAnalytics : AnalyticsPlugin {
    override val status: StateFlow<WeftAnalyticsStatus> =
        MutableStateFlow(WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.NoAdapter))

    override val events: Flow<WeftAnalyticsEvent> = emptyFlow()

    override val issues: Flow<WeftAnalyticsIssue> = emptyFlow()

    override fun track(event: WeftAnalyticsEvent): Unit = Unit

    override fun screen(screen: WeftAnalyticsScreen): Unit = Unit

    override fun identify(identity: WeftAnalyticsIdentity?): Unit = Unit

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>): Unit = Unit

    override fun record(error: WeftAnalyticsError): Unit = Unit

    override fun setConsent(consent: WeftAnalyticsConsent): Unit = Unit

    override fun setCrashKeys(keys: Map<String, String>): Unit = Unit

    override fun breadcrumb(message: String, category: String?): Unit = Unit

    override suspend fun flush(): Unit = Unit
}

/**
 * The analytics plugin that owns more than one adapter.
 *
 * It is the only place that applies consent, the pre-consent buffer, the provider limits from
 * [WeftAnalyticsRules], and failure isolation, so two providers cannot receive differently
 * sanitized copies of one event and one misbehaving provider cannot stop the others.
 *
 * ```kotlin
 * val analytics = CompositeAnalytics(
 *     adapters = listOf(FirebaseAnalyticsAdapter(context)),
 *     crashAdapters = listOf(FirebaseCrashlyticsAdapter()),
 * )
 * analytics.setConsent(WeftAnalyticsConsent.Granted)
 * ```
 *
 * Consent starts at [WeftAnalyticsConsent.Unknown]: calls are held in memory (up to [bufferLimit])
 * and replay in order once consent is granted. Denial discards them and closes every adapter.
 */
public class CompositeAnalytics(
    private val adapters: List<WeftAnalyticsAdapter>,
    private val crashAdapters: List<WeftCrashAdapter> = emptyList(),
    private val rules: WeftAnalyticsRules = WeftAnalyticsRules(),
    initialConsent: WeftAnalyticsConsent = WeftAnalyticsConsent.Unknown,
    private val bufferLimit: Int = 200,
    private val dispatch: WeftAnalyticsDispatch = WeftAnalyticsDispatch.Sequential,
) : AnalyticsPlugin {
    private val mutableStatus = MutableStateFlow<WeftAnalyticsStatus>(
        WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.NoAdapter),
    )
    private val eventMirror = MutableSharedFlow<WeftAnalyticsEvent>(extraBufferCapacity = 64)
    private val issueMirror = MutableSharedFlow<WeftAnalyticsIssue>(extraBufferCapacity = 64)
    private val failedAdapters = MutableStateFlow<List<String>>(emptyList())
    private val failedCrashAdapters = MutableStateFlow<List<String>>(emptyList())
    private val buffer = ArrayDeque<BufferedCall>()
    private val parallelJob: Job? =
        if (dispatch == WeftAnalyticsDispatch.Concurrent) SupervisorJob() else null
    private val parallelScope: CoroutineScope? =
        parallelJob?.let { job -> CoroutineScope(job + Dispatchers.Default) }

    private var consent: WeftAnalyticsConsent = initialConsent
    private var isClosed: Boolean = false

    override val status: StateFlow<WeftAnalyticsStatus> get() = mutableStatus

    override val events: Flow<WeftAnalyticsEvent> get() = eventMirror

    override val issues: Flow<WeftAnalyticsIssue> get() = issueMirror

    init {
        require(bufferLimit >= 0) { "bufferLimit must not be negative, but was $bufferLimit" }
        recomputeStatus()
    }

    override fun track(event: WeftAnalyticsEvent) {
        when (val outcome = rules.normalize(event)) {
            is WeftAnalyticsOutcome.Rejected -> reportViolations(outcome.violations, "event \"${event.name}\"")
            is WeftAnalyticsOutcome.Accepted -> {
                reportViolations(outcome.violations, "event \"${outcome.value.name}\"")
                deliver(BufferedCall.Track(outcome.value))
            }
        }
    }

    override fun screen(screen: WeftAnalyticsScreen) {
        when (val outcome = rules.normalize(screen)) {
            is WeftAnalyticsOutcome.Rejected -> reportViolations(outcome.violations, "screen \"${screen.name}\"")
            is WeftAnalyticsOutcome.Accepted -> {
                reportViolations(outcome.violations, "screen \"${outcome.value.name}\"")
                deliver(BufferedCall.Screen(outcome.value))
            }
        }
    }

    override fun identify(identity: WeftAnalyticsIdentity?) {
        if (identity == null) {
            deliver(BufferedCall.Identify(null))
            return
        }
        when (val outcome = rules.normalize(identity)) {
            is WeftAnalyticsOutcome.Rejected -> reportViolations(outcome.violations, "identity")
            is WeftAnalyticsOutcome.Accepted -> {
                reportViolations(outcome.violations, "identity")
                deliver(BufferedCall.Identify(outcome.value))
            }
        }
    }

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
        when (val outcome = rules.normalizeUserProperties(properties)) {
            is WeftAnalyticsOutcome.Rejected -> reportViolations(outcome.violations, "user properties")
            is WeftAnalyticsOutcome.Accepted -> {
                reportViolations(outcome.violations, "user properties")
                deliver(BufferedCall.Properties(outcome.value))
            }
        }
    }

    override fun record(error: WeftAnalyticsError) {
        deliver(BufferedCall.Record(error))
    }

    override fun setCrashKeys(keys: Map<String, String>) {
        if (!isDelivering()) {
            reportDrop("crash keys")
            return
        }
        forEachCrashAdapter { adapter ->
            try {
                adapter.setKeys(keys)
            } catch (failure: Throwable) {
                reportAdapterFailure(adapter.name, failure, failedCrashAdapters)
            }
        }
    }

    override fun breadcrumb(message: String, category: String?) {
        if (!isDelivering()) {
            reportDrop("breadcrumb")
            return
        }
        forEachCrashAdapter { adapter ->
            try {
                adapter.breadcrumb(message, category)
            } catch (failure: Throwable) {
                reportAdapterFailure(adapter.name, failure, failedCrashAdapters)
            }
        }
    }

    override fun setConsent(consent: WeftAnalyticsConsent) {
        if (isClosed) {
            mutateIssues(WeftAnalyticsIssue.Dropped(WeftAnalyticsDropReason.Closed, "consent"))
            return
        }
        this.consent = consent
        when (consent) {
            WeftAnalyticsConsent.Granted -> replayBuffer()
            WeftAnalyticsConsent.Denied -> {
                buffer.clear()
                adapters.forEach { adapter -> runCatching { adapter.close() } }
                crashAdapters.forEach { adapter -> runCatching { adapter.flush() } }
            }
            WeftAnalyticsConsent.Unknown -> Unit
        }
        recomputeStatus()
    }

    override suspend fun flush() {
        if (!isDelivering()) {
            reportDrop("flush")
            return
        }
        for (adapter in adapters) {
            try {
                adapter.flush()
            } catch (failure: Throwable) {
                reportAdapterFailure(adapter.name, failure, failedAdapters)
            }
        }
        for (adapter in crashAdapters) {
            try {
                adapter.flush()
            } catch (failure: Throwable) {
                reportAdapterFailure(adapter.name, failure, failedCrashAdapters)
            }
        }
        recomputeStatus()
    }

    /** Closes every adapter and drops later calls. */
    public fun close() {
        if (isClosed) return
        isClosed = true
        buffer.clear()
        adapters.forEach { adapter -> runCatching { adapter.close() } }
        parallelJob?.cancel()
        recomputeStatus()
    }

    private fun deliver(call: BufferedCall) {
        if (isClosed) {
            mutateIssues(WeftAnalyticsIssue.Dropped(WeftAnalyticsDropReason.Closed, call.label()))
            return
        }
        if (consent == WeftAnalyticsConsent.Denied) {
            mutateIssues(WeftAnalyticsIssue.Dropped(WeftAnalyticsDropReason.ConsentDenied, call.label()))
            return
        }
        if (consent == WeftAnalyticsConsent.Unknown) {
            bufferCall(call)
            return
        }
        dispatch(call)
    }

    private fun bufferCall(call: BufferedCall) {
        if (bufferLimit == 0) {
            mutateIssues(
                WeftAnalyticsIssue.Dropped(
                    WeftAnalyticsDropReason.BufferFull,
                    "${call.label()} was dropped because the pre-consent buffer is disabled",
                ),
            )
            recomputeStatus()
            return
        }
        while (buffer.size >= bufferLimit) {
            buffer.removeFirst()
            mutateIssues(
                WeftAnalyticsIssue.Dropped(
                    WeftAnalyticsDropReason.BufferFull,
                    "the pre-consent buffer holds $bufferLimit calls, so the oldest was dropped",
                ),
            )
        }
        buffer.addLast(call)
        recomputeStatus()
    }

    private fun replayBuffer() {
        if (buffer.isEmpty()) return
        val pending = buffer.toList()
        buffer.clear()
        pending.forEach { call -> dispatch(call) }
    }

    private fun dispatch(call: BufferedCall) {
        when (call) {
            is BufferedCall.Track -> {
                eventMirror.tryEmit(call.event)
                forEachAdapter { adapter ->
                    val accepted = adapter.accept(call.event) ?: return@forEachAdapter
                    adapter.track(accepted)
                }
            }
            is BufferedCall.Screen -> forEachAdapter { adapter -> adapter.screen(call.screen) }
            is BufferedCall.Identify -> forEachAdapter { adapter -> adapter.identify(call.identity) }
            is BufferedCall.Properties ->
                forEachAdapter { adapter -> adapter.setUserProperties(call.properties) }
            is BufferedCall.Record -> {
                if (crashAdapters.isNotEmpty()) {
                    forEachCrashAdapter { adapter -> adapter.record(call.error) }
                } else {
                    // No crash reporter is installed, so keep the error in the event stream instead
                    // of losing it silently.
                    forEachAdapter { adapter ->
                        adapter.track(nonFatalEvent(call.error))
                    }
                }
            }
        }
    }

    private fun forEachAdapter(action: (WeftAnalyticsAdapter) -> Unit) {
        for (adapter in adapters) {
            val run = {
                try {
                    action(adapter)
                } catch (failure: Throwable) {
                    reportAdapterFailure(adapter.name, failure, failedAdapters)
                }
            }
            val scope = parallelScope
            if (scope == null) run() else scope.launch { run() }
        }
    }

    private fun forEachCrashAdapter(action: (WeftCrashAdapter) -> Unit) {
        for (adapter in crashAdapters) {
            val run = {
                try {
                    action(adapter)
                } catch (failure: Throwable) {
                    reportAdapterFailure(adapter.name, failure, failedCrashAdapters)
                }
            }
            val scope = parallelScope
            if (scope == null) run() else scope.launch { run() }
        }
    }

    private fun isDelivering(): Boolean =
        !isClosed && consent == WeftAnalyticsConsent.Granted

    private fun reportDrop(operation: String) {
        val reason = when {
            isClosed -> WeftAnalyticsDropReason.Closed
            consent == WeftAnalyticsConsent.Denied -> WeftAnalyticsDropReason.ConsentDenied
            else -> WeftAnalyticsDropReason.ConsentUnknown
        }
        mutateIssues(WeftAnalyticsIssue.Dropped(reason, operation))
    }

    private fun reportViolations(
        violations: List<WeftAnalyticsIssue.RuleViolation>,
        label: String,
    ) {
        violations.forEach { violation ->
            mutateIssues(
                WeftAnalyticsIssue.RuleViolation(
                    violation.rule,
                    "$label: ${violation.detail}",
                ),
            )
        }
    }

    private fun reportAdapterFailure(
        adapter: String,
        failure: Throwable,
        target: MutableStateFlow<List<String>>,
    ) {
        mutateIssues(
            WeftAnalyticsIssue.AdapterFailure(
                adapter = adapter,
                message = failure.message ?: failure::class.simpleName ?: "unknown failure",
            ),
        )
        target.value = (target.value + adapter).distinct()
        recomputeStatus()
    }

    private fun mutateIssues(issue: WeftAnalyticsIssue) {
        issueMirror.tryEmit(issue)
    }

    private fun recomputeStatus() {
        val names = adapters.map { adapter -> adapter.name }
        mutableStatus.value = when {
            isClosed -> WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.Closed)
            consent == WeftAnalyticsConsent.Denied ->
                WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.ConsentDenied)
            adapters.isEmpty() -> WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.NoAdapter)
            adapters.none { adapter -> adapter.providesSink } ->
                WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.Unavailable)
            consent == WeftAnalyticsConsent.Unknown ->
                WeftAnalyticsStatus.Buffering(buffer.size)
            failedAdapters.value.isEmpty() -> WeftAnalyticsStatus.Ready(names)
            else -> {
                val failed = failedAdapters.value
                val ready = names.filterNot { name -> name in failed }
                if (ready.isEmpty()) {
                    WeftAnalyticsStatus.Off(WeftAnalyticsOffReason.Unavailable)
                } else {
                    WeftAnalyticsStatus.Degraded(ready = ready, failed = failed)
                }
            }
        }
    }
}

/** One call held while consent is unknown or replayed after consent is granted. */
internal sealed interface BufferedCall {
    fun label(): String

    data class Track(val event: WeftAnalyticsEvent) : BufferedCall {
        override fun label(): String = "event \"${event.name}\""
    }

    data class Screen(val screen: WeftAnalyticsScreen) : BufferedCall {
        override fun label(): String = "screen \"${screen.name}\""
    }

    data class Identify(val identity: WeftAnalyticsIdentity?) : BufferedCall {
        override fun label(): String = "identity"
    }

    data class Properties(val properties: Map<String, WeftAnalyticsValue>) : BufferedCall {
        override fun label(): String = "user properties"
    }

    data class Record(val error: WeftAnalyticsError) : BufferedCall {
        override fun label(): String = "error \"${error.name}\""
    }
}

/** The event a non-fatal error becomes when no crash reporter is installed. */
internal fun nonFatalEvent(error: WeftAnalyticsError): WeftAnalyticsEvent = WeftAnalyticsEvent(
    name = NON_FATAL_EVENT_NAME,
    parameters = buildMap {
        put("name", WeftAnalyticsValue.Text(cleanText(error.name, WeftAnalyticsRules.MAX_PARAMETER_TEXT_LENGTH)))
        put("kind", WeftAnalyticsValue.Text(error.kind.name.lowercase()))
        error.context.forEach { (key, value) ->
            put(key, WeftAnalyticsValue.Text(cleanText(value, WeftAnalyticsRules.MAX_PARAMETER_TEXT_LENGTH)))
        }
    },
)

/** Name of the event a non-fatal error becomes on a provider without a crash reporter. */
public const val NON_FATAL_EVENT_NAME: String = "weft_non_fatal"
