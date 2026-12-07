package run.thespot.weft.share

/**
 * A parsed deep link.
 *
 * The model keeps only what routing needs and preserves the original text in [raw], so a feature can
 * log exactly what arrived. Parsing is platform-free: Android `Uri`, iOS `NSURL`, Desktop arguments,
 * and the browser `location` all arrive here as strings, which is why the parser and its tests run in
 * `commonTest` without a device.
 *
 * @param scheme the lowercased scheme, for example `weft` or `https`.
 * @param host the lowercased host, or `null` for a link without an authority (`weft:/record/42`).
 * @param port the explicit port, normalized to `null` when it is the scheme's default.
 * @param path the percent-decoded path segments; empty segments are dropped.
 * @param query the percent-decoded query, in the order the link wrote it, with repeated keys kept.
 * @param fragment the fragment exactly as written; routing ignores it and passes it through.
 * @param raw the text the link was parsed from.
 */
public data class WeftLink(
    public val scheme: String,
    public val host: String?,
    public val port: Int?,
    public val path: List<String>,
    public val query: Map<String, List<String>>,
    public val fragment: String?,
    public val raw: String,
) {
    /** Rebuilds a canonical URI string from the parsed parts. */
    public fun toUriString(): String = buildString {
        append(scheme)
        append(':')
        if (host != null) {
            append("//")
            append(host)
            if (port != null) {
                append(':')
                append(port)
            }
            for (segment in path) {
                append('/')
                append(encodeSegment(segment))
            }
        } else {
            path.forEachIndexed { index, segment ->
                if (index > 0) append('/')
                append(encodeSegment(segment))
            }
        }
        if (query.isNotEmpty()) {
            append('?')
            var first = true
            for ((key, values) in query) {
                for (value in values) {
                    if (!first) append('&')
                    first = false
                    append(encodeQueryPart(key))
                    append('=')
                    append(encodeQueryPart(value))
                }
            }
        }
        if (fragment != null) {
            append('#')
            append(fragment)
        }
    }

    /** The first value of the query parameter [name], or `null`. */
    public fun queryParameter(name: String): String? = query[name]?.firstOrNull()

    /** Every value of the query parameter [name], in order. */
    public fun queryParameters(name: String): List<String> = query[name].orEmpty()

    public companion object {
        /**
         * The marker for a relative route token (`record/42`), which has no scheme.
         *
         * [resolvePushRoute][WeftDeepLinkResolver.resolvePushRoute] promotes such a token with the
         * configured default scheme; nothing else constructs a link with this scheme.
         */
        public val NO_SCHEME: String = ""

        /** Parses [raw], throwing [WeftLinkException] when it is not a link. */
        public fun parse(raw: String): WeftLink = WeftLinkParser.parse(raw)

        /** Parses [raw], returning `null` instead of throwing. */
        public fun parseOrNull(raw: String): WeftLink? = try {
            parse(raw)
        } catch (exception: WeftLinkException) {
            null
        }
    }
}

/** Why a string is not a usable link. */
public enum class WeftLinkFailure {
    /** The string is empty or only whitespace. */
    Empty,

    /** The string has a scheme but breaks the `scheme://authority/path?query#fragment` grammar. */
    MalformedLink,

    /** The string has no scheme at all, for example a bare `record/42`. */
    MissingScheme,

    /** The authority carries a port that is not a number between 1 and 65535. */
    InvalidPort,

    /** A percent escape is truncated or is not hexadecimal. */
    InvalidPercentEncoding,
}

/**
 * The failure [WeftLink.parse] raises.
 *
 * @param failure which grammar rule the string broke.
 * @param message diagnostic text for logs, not for the end user.
 * @param cause the decoding exception underneath, when there was one.
 */
public class WeftLinkException(
    public val failure: WeftLinkFailure,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

private val SCHEME_PATTERN = Regex("^[A-Za-z][A-Za-z0-9+.\\-]*$")

/**
 * The RFC 3986 subset this module parses: `scheme ":" ["//" authority] path ["?" query] ["#" fragment]`.
 *
 * The parser is deliberately strict about the scheme and the port, because a deep link is outside
 * input: `Dropped(MalformedLink)` tells the app that the string was never a link, whereas a silently
 * accepted typo would send the app to a random screen.
 */
internal object WeftLinkParser {
    fun parse(raw: String): WeftLink {
        if (raw.isBlank()) {
            throw WeftLinkException(WeftLinkFailure.Empty, "the link is empty")
        }
        val schemeEnd = schemeColon(raw)
        if (schemeEnd < 0) {
            throw WeftLinkException(
                WeftLinkFailure.MissingScheme,
                "the link has no scheme: '$raw'",
            )
        }
        val schemeText = raw.substring(0, schemeEnd)
        if (!SCHEME_PATTERN.matches(schemeText)) {
            throw WeftLinkException(
                WeftLinkFailure.MalformedLink,
                "the scheme '$schemeText' breaks the RFC 3986 scheme grammar",
            )
        }
        val scheme = schemeText.lowercase()

        var rest = raw.substring(schemeEnd + 1)
        var fragment: String? = null
        val hash = rest.indexOf('#')
        if (hash >= 0) {
            fragment = rest.substring(hash + 1)
            rest = rest.substring(0, hash)
        }
        var query: Map<String, List<String>> = emptyMap()
        val question = rest.indexOf('?')
        if (question >= 0) {
            query = parseQuery(rest.substring(question + 1))
            rest = rest.substring(0, question)
        }

        var host: String? = null
        var port: Int? = null
        var pathText = rest
        if (rest.startsWith("//")) {
            val afterAuthority = rest.substring(2)
            val slash = afterAuthority.indexOf('/')
            val authority = if (slash >= 0) afterAuthority.substring(0, slash) else afterAuthority
            pathText = if (slash >= 0) afterAuthority.substring(slash) else ""
            val at = authority.lastIndexOf('@')
            val hostPort = if (at >= 0) authority.substring(at + 1) else authority
            if (hostPort.isEmpty()) {
                throw WeftLinkException(
                    WeftLinkFailure.MalformedLink,
                    "the authority has no host: '$raw'",
                )
            }
            val hostEnd = hostPort.lastIndexOf(':')
            val hostText: String
            if (hostEnd >= 0 && !hostPort.startsWith("[")) {
                hostText = hostPort.substring(0, hostEnd)
                port = parsePort(scheme, hostPort.substring(hostEnd + 1), raw)
            } else {
                hostText = hostPort
            }
            if (hostText.isEmpty()) {
                throw WeftLinkException(
                    WeftLinkFailure.MalformedLink,
                    "the authority has no host: '$raw'",
                )
            }
            host = hostText.lowercase()
        }

        val path = pathText
            .split('/')
            .filter { it.isNotEmpty() }
            .map { percentDecode(it) }

        return WeftLink(
            scheme = scheme,
            host = host,
            port = port,
            path = path,
            query = query,
            fragment = fragment,
            raw = raw,
        )
    }

    /** The index of the scheme colon, or `-1` when the string has no scheme. */
    private fun schemeColon(raw: String): Int {
        for (index in raw.indices) {
            when (raw[index]) {
                ':' -> return index
                '/', '?', '#' -> return -1
            }
        }
        return -1
    }

    private fun parsePort(scheme: String, text: String, raw: String): Int? {
        if (text.isEmpty()) return null
        val port = text.toIntOrNull()
        if (port == null || text.any { !it.isDigit() } || port !in 1..65535) {
            throw WeftLinkException(
                WeftLinkFailure.InvalidPort,
                "the port '$text' in '$raw' is not a number between 1 and 65535",
            )
        }
        val defaultPort = when (scheme) {
            "http" -> 80
            "https" -> 443
            else -> null
        }
        return if (port == defaultPort) null else port
    }

    private fun parseQuery(text: String): Map<String, List<String>> {
        if (text.isEmpty()) return emptyMap()
        val query = LinkedHashMap<String, MutableList<String>>()
        for (pair in text.split('&')) {
            if (pair.isEmpty()) continue
            val equals = pair.indexOf('=')
            val key = percentDecode(if (equals >= 0) pair.substring(0, equals) else pair)
            if (key.isEmpty()) continue
            val value = if (equals >= 0) percentDecode(pair.substring(equals + 1)) else ""
            query.getOrPut(key) { mutableListOf() }.add(value)
        }
        return query.mapValues { (_, values) -> values.toList() }
    }
}

/**
 * Percent-decodes [text] as UTF-8.
 *
 * A link is outside input, so a broken escape is [WeftLinkFailure.InvalidPercentEncoding] rather than
 * a replacement character: the difference between "the sender encoded it wrong" and "the link means
 * something else" matters when the value is a record id.
 */
internal fun percentDecode(text: String): String {
    if ('%' !in text) return text
    val bytes = ArrayList<Byte>(text.length)
    var index = 0
    var literalStart = 0
    while (index < text.length) {
        if (text[index] != '%') {
            index += 1
            continue
        }
        val literal = text.substring(literalStart, index)
        literal.encodeToByteArray().forEach { bytes.add(it) }
        if (index + 2 >= text.length) {
            throw WeftLinkException(
                WeftLinkFailure.InvalidPercentEncoding,
                "the percent escape at $index is truncated",
            )
        }
        val hex = text.substring(index + 1, index + 3)
        val value = hex.toIntOrNull(radix = 16)
            ?: throw WeftLinkException(
                WeftLinkFailure.InvalidPercentEncoding,
                "the percent escape '%$hex' is not hexadecimal",
            )
        bytes.add(value.toByte())
        index += 3
        literalStart = index
    }
    text.substring(literalStart).encodeToByteArray().forEach { bytes.add(it) }
    return bytes.toByteArray().decodeToString(throwOnInvalidSequence = false)
}

private const val UNRESERVED =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
private const val SEGMENT_SAFE = "$UNRESERVED!\$&'()*+,;=:@"
private const val QUERY_SAFE = "$UNRESERVED!\$'()*,;:@"

/** Percent-encodes one path segment so [WeftLink.parse] restores it unchanged. */
internal fun encodeSegment(segment: String): String = encode(segment, SEGMENT_SAFE)

/** Percent-encodes one query key or value so [WeftLink.parse] restores it unchanged. */
internal fun encodeQueryPart(part: String): String = encode(part, QUERY_SAFE)

private fun encode(text: String, safe: String): String {
    val builder = StringBuilder(text.length)
    for (byte in text.encodeToByteArray()) {
        val value = byte.toInt() and 0xFF
        val character = value.toChar()
        if (value < 0x80 && safe.indexOf(character) >= 0) {
            builder.append(character)
        } else {
            builder.append('%')
            builder.append(HEX[value shr 4])
            builder.append(HEX[value and 0x0F])
        }
    }
    return builder.toString()
}

private const val HEX = "0123456789ABCDEF"
