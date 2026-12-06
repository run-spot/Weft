package run.thespot.weft.map.kakaomap

/**
 * One-line description of a native surface failure: the concrete exception type, its message, its
 * cause chain, and how many rollback failures were attached to it.
 *
 * The wrapper keeps the original throwable as its `cause`, but a caller that only reads
 * `message` or logs `toString()` otherwise sees the generic first line and loses the SDK's reason.
 * The chain is bounded so a deeply nested exception cannot turn one log line into a page, and a
 * cause cycle cannot loop here.
 */
internal fun Throwable.surfaceFailureDetail(maxCauses: Int = 2): String {
    val seen = mutableListOf<Throwable>()
    val parts = mutableListOf<String>()
    var current: Throwable? = this
    while (true) {
        val failure = current ?: break
        if (parts.size > maxCauses || seen.any { it === failure }) break
        seen += failure
        parts += failure.describe()
        current = failure.cause
    }
    val suppressed = suppressedExceptions.size
    val suffix = when {
        suppressed == 0 -> ""
        suppressed == 1 -> " (1 suppressed)"
        else -> " ($suppressed suppressed)"
    }
    return parts.joinToString(separator = " <- ") + suffix
}

private fun Throwable.describe(): String {
    val type = this::class.simpleName?.takeIf { it.isNotBlank() }
        ?: this::class.qualifiedName
        ?: "Throwable"
    val detail = message?.trim()?.takeIf { it.isNotEmpty() } ?: return type
    return "$type: $detail"
}
