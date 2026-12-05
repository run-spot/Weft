package run.thespot.weft.push

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Decodes one remote notification envelope into the provider-neutral [PushRemoteMessage].
 *
 * The Desktop stream and the Web push service worker both deliver the payload as text, so the
 * payload is parsed once here instead of once per platform. The envelope accepts the reserved FCM
 * keys (`weft.title`, `weft.body`, ...) and their short forms (`title`, `body`, ...), because a
 * backend commonly addresses mobile through FCM and Desktop/Web through its own stream with one
 * message shape.
 *
 * Custom fields are the scalars of a nested `data` object plus `weft.data.*` entries and any other
 * scalar top-level field. Objects and arrays are not flattened; they are dropped so a large
 * payload cannot silently become notification text.
 */
internal object PushPayloadCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val reservedTopLevelKeys: Set<String> = setOf(
        "title",
        "body",
        "type",
        "route",
        "messageId",
        "id",
        "sentAt",
        "timestamp",
        "data",
        "notification",
        "alert",
        "aps",
    )

    /** Returns the normalized message, or `null` when the text is not a notification envelope. */
    fun decode(payload: String): PushRemoteMessage? {
        val text = payload.trim()
        if (text.isEmpty()) return null
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        if (root.string(PushPayloadKeys.LOCAL_NOTIFICATION) == "true") return null

        val notification = root["notification"] as? JsonObject
        val alert = root["alert"]
        val alertObject = alert as? JsonObject

        val title = root.string(PushPayloadKeys.TITLE)
            ?: root.string("title")
            ?: notification.string("title")
            ?: alertObject.string("title")
        val body = root.string(PushPayloadKeys.BODY)
            ?: root.string("body")
            ?: notification.string("body")
            ?: when (alert) {
                is JsonPrimitive -> alert.textValueOrNull()
                is JsonObject -> alert.string("body")
                else -> null
            }
        val type = root.string(PushPayloadKeys.TYPE) ?: root.string("type")
        val route = root.string(PushPayloadKeys.ROUTE) ?: root.string("route")
        val messageId = root.string(PushPayloadKeys.MESSAGE_ID)
            ?: root.string("messageId")
            ?: root.string("id")
        val sentAt = root.string(PushPayloadKeys.SENT_AT)
            ?: root.string("sentAt")
            ?: root.string("timestamp")

        val customData = buildMap {
            root.forEach { (key, element) ->
                when {
                    key.startsWith(PushPayloadKeys.DATA_PREFIX) -> {
                        element.textValueOrNull()?.let { put(key.removePrefix(PushPayloadKeys.DATA_PREFIX), it) }
                    }

                    key.startsWith(PushPayloadKeys.PREFIX) || key in reservedTopLevelKeys -> Unit
                    else -> element.textValueOrNull()?.let { put(key, it) }
                }
            }
            (root["data"] as? JsonObject)?.forEach { (key, element) ->
                element.textValueOrNull()?.let { put(key, it) }
            }
        }

        return PushRemoteMessage(
            messageId = messageId,
            type = type,
            title = title,
            body = body,
            route = route,
            data = customData,
            sentAt = sentAt,
        )
    }

    /** Encodes custom fields for the JavaScript side, which keeps no JSON writer of its own. */
    fun encodeData(data: Map<String, String>): String {
        if (data.isEmpty()) return "{}"
        return buildJsonObject { data.forEach { (key, value) -> put(key, value) } }.toString()
    }

    private fun JsonObject?.string(key: String): String? = this?.get(key)?.textValueOrNull()

    private fun JsonElement.textValueOrNull(): String? = when (this) {
        is JsonPrimitive -> if (this is JsonNull) null else content
        is JsonObject -> if (isEmpty()) "" else null
        else -> null
    }
}
