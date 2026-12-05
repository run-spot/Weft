package run.thespot.weft.game.unity

import kotlinx.serialization.Serializable
import run.thespot.weft.core.game.WeftGameMessage

/**
 * One report the Unity WebGL runtime sends back to Weft.
 *
 * The browser page cannot call a Kotlin object, so the runtime queues reports as JSON records and
 * the Kotlin side drains that queue. [UnityBridgeEvent] is the typed form of one record, which keeps
 * the state machine testable without a browser.
 */
internal sealed interface UnityBridgeEvent {
    /** The build finished loading and the game loop is running. */
    data object Ready : UnityBridgeEvent

    /** The build is loading; [progress] is `0f..1f` or `null` when Unity reports none. */
    data class Loading(val progress: Float?) : UnityBridgeEvent

    /** The build or a message failed; [message] is operator-facing text. */
    data class Failed(val message: String) : UnityBridgeEvent

    /** The game sent a message to Weft code. */
    data class Message(val target: String, val method: String, val payload: String) : UnityBridgeEvent
}

/**
 * JSON shape of one queued record.
 *
 * The field names are the contract with the JavaScript runtime in [UnityWebRuntime.source] and
 * with the `WeftUnity_*` `.jslib` functions documented in
 * `docs/architecture/games.md`: `type` is one of `ready`, `loading`, `error`, and `message`, and
 * the remaining fields are read for the matching type only.
 */
@Serializable
internal data class UnityBridgeRecord(
    val type: String,
    val progress: Double? = null,
    val message: String? = null,
    val target: String? = null,
    val method: String? = null,
    val payload: String? = null,
)

/** Translates the runtime's queue into [UnityBridgeEvent] values. */
internal object UnityWebProtocol {
    /** Separator the runtime uses between records of one `popEvents()` call. */
    const val RECORD_SEPARATOR: Char = '\n'

    /**
     * Decodes the newline-delimited records [raw] carries.
     *
     * A record that is not valid JSON, names an unknown type, or lacks the fields its type needs is
     * dropped: the page is remote content from the app's own build, but a malformed record must not
     * take the surface down or publish a message with an empty target.
     */
    fun decode(raw: String): List<UnityBridgeEvent> {
        if (raw.isEmpty()) return emptyList()
        return raw.split(RECORD_SEPARATOR).mapNotNull(::decodeRecord)
    }

    private fun decodeRecord(line: String): UnityBridgeEvent? {
        val text = line.trim()
        if (text.isEmpty()) return null
        val record = try {
            weftUnityJson.decodeFromString(UnityBridgeRecord.serializer(), text)
        } catch (_: Exception) {
            return null
        }
        return when (record.type) {
            "ready" -> UnityBridgeEvent.Ready
            "loading" -> UnityBridgeEvent.Loading(progressOf(record.progress))
            "error" -> UnityBridgeEvent.Failed(
                record.message?.takeIf { it.isNotBlank() } ?: DEFAULT_ERROR_MESSAGE,
            )
            "message" -> messageOf(record)
            else -> null
        }
    }

    /**
     * Clamps a reported progress value.
     *
     * A missing, infinite, or non-numeric value becomes `null` - the "no measurable progress" the
     * contract allows - instead of failing the whole surface.
     */
    private fun progressOf(value: Double?): Float? {
        val progress = value ?: return null
        if (!progress.isFinite()) return null
        return progress.coerceIn(0.0, 1.0).toFloat()
    }

    /** A message record with a usable target and method, or `null` when it would be unroutable. */
    private fun messageOf(record: UnityBridgeRecord): UnityBridgeEvent.Message? {
        val target = record.target?.trim().orEmpty()
        val method = record.method?.trim().orEmpty()
        if (target.isEmpty() || method.isEmpty()) return null
        return UnityBridgeEvent.Message(
            target = target,
            method = method,
            payload = record.payload.orEmpty(),
        )
    }

    /** Message the surface shows when the build reports an error without text. */
    const val DEFAULT_ERROR_MESSAGE: String = "The Unity WebGL build reported an error."

    /** Encodes [message] as the record the runtime would queue for it; used by tests. */
    fun encodeMessage(message: WeftGameMessage): String =
        weftUnityJson.encodeToString(
            UnityBridgeRecord.serializer(),
            UnityBridgeRecord(
                type = "message",
                target = message.target,
                method = message.method,
                payload = message.payload,
            ),
        )
}
