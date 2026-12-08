@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.analytics

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/**
 * `gtag` behind [WeftAnalyticsAdapter] on the Web.
 *
 * The page owns the gtag script, its measurement id, and its consent mode; the adapter only forwards
 * events. `googleAnalytics` in the page's `gtag` global is what every call ends in, so an app that
 * already loads gtag needs no extra setup:
 *
 * ```kotlin
 * WeftAnalytics { adapters = listOf(WebGtagAnalyticsAdapter("G-XXXXXXX")); consent = consent }
 * ```
 *
 * A page that never loaded gtag reports [providesSink] `false`, so the plugin shows
 * [WeftAnalyticsStatus.Off] with [WeftAnalyticsOffReason.Unavailable] instead of pretending to send.
 */
public class WebGtagAnalyticsAdapter(
    private val measurementId: String? = null,
) : WeftAnalyticsAdapter {
    override val name: String = "gtag"

    init {
        installWebAnalyticsRuntime()
        if (measurementId != null) webAnalyticsConfigure(measurementId)
    }

    override val providesSink: Boolean get() = webAnalyticsHasSink()

    override fun track(event: WeftAnalyticsEvent) {
        webAnalyticsEvent(event.name, WeftAnalyticsEventCodec.encodeParameters(event.parameters))
    }

    override fun screen(screen: WeftAnalyticsScreen) {
        val parameters = buildMap {
            put("page_title", screen.name)
            screen.className?.let { put("page_location_class", it) }
            putAll(screen.parameters.mapValues { (_, value) -> value.asText() })
        }
        webAnalyticsEvent("page_view", jsonOf(parameters))
    }

    override fun identify(identity: WeftAnalyticsIdentity?) {
        webAnalyticsSetUser(identity?.userId ?: "")
        identity?.traits?.forEach { (key, value) -> webAnalyticsSetProperty(key, value.asText()) }
    }

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
        properties.forEach { (key, value) -> webAnalyticsSetProperty(key, value.asText()) }
    }

    override suspend fun flush(): Unit = Unit

    override fun close(): Unit = Unit
}

/** The Web entry point: installs the page bridge so an app can call it before installing the plugin. */
public object WeftAnalyticsWeb {
    /** Installs the `globalThis.__weftAnalytics` bridge and configures [measurementId] when given. */
    public fun install(measurementId: String? = null): Boolean {
        installWebAnalyticsRuntime()
        if (measurementId != null) webAnalyticsConfigure(measurementId)
        return webAnalyticsHasSink()
    }
}

/** Installs the page's analytics bridge once per document. */
internal fun installWebAnalyticsRuntime(): Unit = js(
    """{
        if (globalThis.__weftAnalytics) return;
        var configured = '';
        function gtag() { return (typeof globalThis.gtag === 'function') ? globalThis.gtag : null; }
        globalThis.__weftAnalytics = {
            hasSink: function () { return gtag() !== null; },
            configure: function (measurementId) {
                if (!measurementId || configured === measurementId) return;
                var sender = gtag();
                if (!sender) return;
                sender('config', measurementId);
                configured = measurementId;
            },
            event: function (name, parametersJson) {
                var sender = gtag();
                if (!sender) return;
                var parameters = {};
                try { parameters = JSON.parse(parametersJson || '{}'); } catch (error) { parameters = {}; }
                sender('event', name, parameters);
            },
            setUser: function (userId) {
                var sender = gtag();
                if (!sender) return;
                sender('set', { user_id: userId });
            },
            setProperty: function (name, value) {
                var sender = gtag();
                if (!sender) return;
                var properties = {};
                properties[name] = value;
                sender('set', properties);
            }
        };
    }""",
)

/** Whether the page loaded gtag. */
internal fun webAnalyticsHasSink(): Boolean =
    js("globalThis.__weftAnalytics ? globalThis.__weftAnalytics.hasSink() : false")

/** Configures the page's gtag with a measurement id, once. */
internal fun webAnalyticsConfigure(measurementId: String): Unit =
    js("{ if (globalThis.__weftAnalytics) globalThis.__weftAnalytics.configure(measurementId); }")

/** Sends one event with a JSON parameter object. */
internal fun webAnalyticsEvent(name: String, parametersJson: String): Unit =
    js("{ if (globalThis.__weftAnalytics) globalThis.__weftAnalytics.event(name, parametersJson); }")

/** Sets or clears the gtag user id. */
internal fun webAnalyticsSetUser(userId: String): Unit =
    js("{ if (globalThis.__weftAnalytics) globalThis.__weftAnalytics.setUser(userId); }")

/** Sets one gtag user property. */
internal fun webAnalyticsSetProperty(name: String, value: String): Unit =
    js("{ if (globalThis.__weftAnalytics) globalThis.__weftAnalytics.setProperty(name, value); }")

/** Encodes a flat string map as JSON, for the `page_view` call. */
internal fun jsonOf(values: Map<String, String>): String {
    val entries = values.entries.joinToString(",") { (key, value) ->
        "\"${escapeJson(key)}\":\"${escapeJson(value)}\""
    }
    return "{$entries}"
}

private fun escapeJson(value: String): String {
    val builder = StringBuilder(value.length)
    for (character in value) {
        when (character) {
            '"' -> builder.append("\\\"")
            '\\' -> builder.append("\\\\")
            '\n' -> builder.append("\\n")
            '\r' -> builder.append("\\r")
            '\t' -> builder.append("\\t")
            else -> builder.append(character)
        }
    }
    return builder.toString()
}

/** The Web sentinel store: one key in the page's `localStorage`. */
internal class WebWeftCrashSentinelStore(private val key: String) : WeftCrashSentinelStore {
    override fun wasSessionOpen(): Boolean = webStorageGet(key).isNotEmpty()

    override fun openSession() {
        webStorageSet(key, "open")
    }

    override fun closeSession() {
        webStorageRemove(key)
    }
}

public actual fun createWeftCrashSentinelStore(name: String): WeftCrashSentinelStore =
    WebWeftCrashSentinelStore(name)
