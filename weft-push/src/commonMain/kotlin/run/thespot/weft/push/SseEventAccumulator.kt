package run.thespot.weft.push

/**
 * Splits a `text/event-stream` body into event payloads.
 *
 * The reader hands [append] one line at a time, exactly as it arrived minus the line terminator.
 * A blank line closes the current event; the accumulated `data:` lines are returned then. Comment
 * lines (`: keep-alive`) and the `event:`, `id:`, and `retry:` fields are ignored because a push
 * envelope carries its own type and the runtime performs its own reconnect backoff.
 */
internal class SseEventAccumulator {
    private val data = StringBuilder()
    private var hasData = false

    /** Adds one line and returns the event payload when the line closes a non-empty event. */
    fun append(line: String): String? {
        val normalized = line.removeSuffix("\r")
        if (normalized.isEmpty()) {
            if (!hasData) return null
            hasData = false
            val payload = data.toString()
            data.clear()
            return payload
        }

        if (normalized.startsWith(":")) return null

        val separator = normalized.indexOf(':')
        val field = if (separator < 0) normalized else normalized.substring(0, separator)
        if (field != "data") return null

        var value = if (separator < 0) "" else normalized.substring(separator + 1)
        if (value.startsWith(" ")) value = value.substring(1)

        if (hasData) data.append('\n')
        data.append(value)
        hasData = true
        return null
    }
}
