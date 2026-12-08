package run.thespot.weft.analytics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Encodes an event as JSON.
 *
 * The formats that need a text payload use it — the Web `gtag` bridge parses one JSON string rather
 * than marshalling a Kotlin map across the boundary, and a debug screen can show the exact event a
 * provider received. The shape is stable:
 *
 * ```json
 * {"name":"share_tapped","parameters":{"kind":"record","count":2,"ratio":0.5,"first":true}}
 * ```
 */
public object WeftAnalyticsEventCodec {
    /** Encodes [event]. */
    public fun encode(event: WeftAnalyticsEvent): String = buildJsonObject {
        put("name", event.name)
        put("parameters", parametersObject(event.parameters))
    }.toString()

    /** Encodes only [parameters], as the parameter object of an event. */
    public fun encodeParameters(parameters: Map<String, WeftAnalyticsValue>): String =
        parametersObject(parameters).toString()

    private fun parametersObject(
        parameters: Map<String, WeftAnalyticsValue>,
    ): JsonObject = buildJsonObject {
        parameters.forEach { (key, value) -> put(key, value.toJson()) }
    }

    /**
     * Decodes an event produced by [encode].
     *
     * @throws IllegalArgumentException when [json] is not an object with a string `name`.
     */
    public fun decode(json: String): WeftAnalyticsEvent {
        val root = Json.parseToJsonElement(json).jsonObject
        val name = root["name"]?.jsonPrimitive?.content
            ?: throw IllegalArgumentException("an encoded event needs a \"name\"")
        val parameters = root["parameters"]?.jsonObject?.mapValues { (_, element) ->
            element.jsonPrimitive.toValue()
        }.orEmpty()
        return WeftAnalyticsEvent(name = name, parameters = parameters)
    }

    private fun WeftAnalyticsValue.toJson(): JsonPrimitive = when (this) {
        is WeftAnalyticsValue.Text -> JsonPrimitive(value)
        is WeftAnalyticsValue.Integer -> JsonPrimitive(value)
        is WeftAnalyticsValue.Decimal -> JsonPrimitive(value)
        is WeftAnalyticsValue.Flag -> JsonPrimitive(value)
    }

    private fun JsonPrimitive.toValue(): WeftAnalyticsValue {
        if (isString) return WeftAnalyticsValue.Text(content)
        booleanOrNull?.let { return WeftAnalyticsValue.Flag(it) }
        longOrNull?.let { return WeftAnalyticsValue.Integer(it) }
        doubleOrNull?.let { return WeftAnalyticsValue.Decimal(it) }
        return WeftAnalyticsValue.Text(content)
    }
}
