package run.thespot.weft.analytics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeout

/**
 * An adapter that keeps what it received, for tests, previews, and debug overlays.
 *
 * It is a real [WeftAnalyticsAdapter], so it can sit beside a provider or replace it entirely:
 *
 * ```kotlin
 * val memory = InMemoryAnalytics()
 * val analytics = WeftAnalytics { adapters = listOf(memory); consent = WeftAnalyticsConsent.Granted }
 * analytics.track(WeftAnalyticsEvent("share_tapped"))
 * assertEquals("share_tapped", memory.awaitEvent("share_tapped").name)
 * ```
 *
 * [limit] bounds the ring buffer so a long session cannot grow without end; the oldest entry is
 * dropped first.
 */
public class InMemoryAnalytics(public val limit: Int = 500) : WeftAnalyticsAdapter {
    override val name: String = "in-memory"

    private val mutableEvents = MutableStateFlow<List<WeftAnalyticsEvent>>(emptyList())
    private val mutableScreens = MutableStateFlow<List<WeftAnalyticsScreen>>(emptyList())
    private val mutableIdentity = MutableStateFlow<WeftAnalyticsIdentity?>(null)
    private val mutableUserProperties = MutableStateFlow<Map<String, WeftAnalyticsValue>>(emptyMap())

    /** Everything recorded so far, oldest first. */
    public val recorded: List<WeftAnalyticsEvent> get() = mutableEvents.value

    /** The same list as an observable state, for a debug screen. */
    public val events: StateFlow<List<WeftAnalyticsEvent>> get() = mutableEvents

    /** Screens recorded through [screen], oldest first. */
    public val screens: StateFlow<List<WeftAnalyticsScreen>> get() = mutableScreens

    /** The last identity passed to [identify], or `null` after sign-out. */
    public val identity: StateFlow<WeftAnalyticsIdentity?> get() = mutableIdentity

    /** The accumulated user properties. */
    public val userProperties: StateFlow<Map<String, WeftAnalyticsValue>> get() = mutableUserProperties

    override fun track(event: WeftAnalyticsEvent) {
        mutableEvents.update { current -> current.append(event) }
    }

    override fun screen(screen: WeftAnalyticsScreen) {
        mutableScreens.update { current -> current.append(screen) }
    }

    override fun identify(identity: WeftAnalyticsIdentity?) {
        mutableIdentity.value = identity
    }

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
        mutableUserProperties.update { current -> current + properties }
    }

    override suspend fun flush(): Unit = Unit

    override fun close(): Unit = Unit

    /** Empties every list and forgets the identity. */
    public fun clear() {
        mutableEvents.value = emptyList()
        mutableScreens.value = emptyList()
        mutableIdentity.value = null
        mutableUserProperties.value = emptyMap()
    }

    /**
     * Waits for an event named [name] and returns it.
     *
     * @throws kotlinx.coroutines.TimeoutCancellationException when [timeoutMillis] passes first.
     */
    public suspend fun awaitEvent(name: String, timeoutMillis: Long = 1_000L): WeftAnalyticsEvent =
        withTimeout(timeoutMillis) {
            mutableEvents.first { recorded -> recorded.any { it.name == name } }
                .first { it.name == name }
        }

    private fun <T> List<T>.append(value: T): List<T> =
        if (limit <= 0) emptyList() else (this + value).takeLast(limit)
}

/**
 * An adapter that writes what it receives to standard output.
 *
 * Meant for a debug or JVM build where a developer wants to see the event stream. Text values are
 * masked by default so a log line cannot leak a user identifier: pass [printValues] `true` only
 * when the values are known to be safe.
 */
public class ConsoleAnalytics(
    override val name: String = "console",
    private val printValues: Boolean = false,
) : WeftAnalyticsAdapter {
    override fun track(event: WeftAnalyticsEvent) {
        emit("event", event.name, event.parameters)
    }

    override fun screen(screen: WeftAnalyticsScreen) {
        emit("screen", screen.name, screen.parameters)
    }

    override fun identify(identity: WeftAnalyticsIdentity?) {
        println("[weft-analytics] identify ${identity?.let { "user set (${it.traits.size} traits)" } ?: "cleared"}")
    }

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
        println("[weft-analytics] user properties ${describe(properties)}")
    }

    override suspend fun flush(): Unit = println("[weft-analytics] flush")

    override fun close(): Unit = println("[weft-analytics] closed")

    private fun emit(kind: String, name: String, parameters: Map<String, WeftAnalyticsValue>) {
        println("[weft-analytics] $kind $name ${describe(parameters)}")
    }

    private fun describe(parameters: Map<String, WeftAnalyticsValue>): String =
        parameters.entries.joinToString(prefix = "{", postfix = "}") { (key, value) ->
            val shown = if (printValues) value.asText() else MASK
            "$key=$shown"
        }

    private companion object {
        const val MASK: String = "***"
    }
}

/**
 * An adapter for a platform that has no analytics provider.
 *
 * Installing it makes [CompositeAnalytics] report [WeftAnalyticsStatus.Off] with
 * [WeftAnalyticsOffReason.Unavailable] instead of [WeftAnalyticsStatus.Ready], so a screen can tell
 * the difference between \"collecting\" and \"accepted nothing\". [dropped] counts what it refused,
 * which is what a debug screen shows to prove nothing was silently lost.
 */
public class NoSinkAnalyticsAdapter(override val name: String) : WeftAnalyticsAdapter {
    override val providesSink: Boolean get() = false

    private val mutableDropped = MutableStateFlow(0)

    /** How many calls this adapter has received and discarded. */
    public val dropped: StateFlow<Int> get() = mutableDropped

    override fun track(event: WeftAnalyticsEvent) {
        mutableDropped.value += 1
    }

    override fun screen(screen: WeftAnalyticsScreen) {
        mutableDropped.value += 1
    }

    override fun identify(identity: WeftAnalyticsIdentity?) {
        mutableDropped.value += 1
    }

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
        mutableDropped.value += 1
    }

    override suspend fun flush(): Unit = Unit

    override fun close(): Unit = Unit
}
