package run.thespot.weft.share

/** How a bound path parameter is converted before a feature reads it. */
public enum class WeftLinkParameterType {
    /** The decoded segment as text. */
    Text,

    /** A 32-bit signed integer; a value that does not convert rejects the link. */
    Integer,

    /** A 64-bit signed integer; a value that does not convert rejects the link. */
    Long,

    /** `true`/`1` and `false`/`0`; anything else rejects the link. */
    Flag,
}

/** One piece of a link's path: a fixed word or a named parameter. */
public sealed interface WeftLinkSegment {
    /** A path segment the link must match exactly. */
    public data class Literal(public val value: String) : WeftLinkSegment

    /** A path segment bound to [name]. */
    public data class Parameter(
        public val name: String,
        public val type: WeftLinkParameterType = WeftLinkParameterType.Text,
    ) : WeftLinkSegment
}

/**
 * One link shape a feature answers.
 *
 * A pattern fixes the path length, so matching is deterministic: there is no wildcard and no
 * "trailing anything", which is what lets the resolver reject an ambiguous pair of patterns at
 * construction time instead of picking one at runtime.
 *
 * @param scheme the scheme this pattern answers, compared case-insensitively. For a universal link
 *   this is `https`; the resolver treats `http` and `https` as the same pattern.
 * @param host the host this pattern answers, or `null` when the pattern only matches links without an
 *   authority (`weft:/record/42`). Two different shapes, not two spellings of one.
 * @param path the path segments; a length of zero matches only the link's own root.
 * @param requiredQuery query keys the link must carry for this pattern to match.
 */
public data class WeftLinkPattern(
    public val scheme: String,
    public val host: String?,
    public val path: List<WeftLinkSegment>,
    public val requiredQuery: Set<String> = emptySet(),
) {
    init {
        require(scheme.isNotBlank()) { "a pattern needs a scheme" }
        require(path.isNotEmpty() || host != null) { "a pattern needs a host or a path" }
        val names = path.filterIsInstance<WeftLinkSegment.Parameter>().map { it.name }
        require(names.all { it.isNotBlank() }) { "a pattern parameter needs a name" }
        require(names.size == names.distinct().size) {
            "a pattern cannot bind one parameter name twice: $names"
        }
        require(path.filterIsInstance<WeftLinkSegment.Literal>().all { it.value.isNotEmpty() }) {
            "a pattern literal cannot be empty"
        }
    }

    /** The number of fixed words this pattern requires, which is what the resolver ranks by. */
    internal val literalCount: Int
        get() = path.count { it is WeftLinkSegment.Literal }

    /** The text form this pattern sorts by when two patterns score the same. */
    internal fun signature(): String = buildString {
        append(scheme.lowercase())
        append("://")
        append(host ?: "")
        append('/')
        for (segment in path) {
            when (segment) {
                is WeftLinkSegment.Literal -> append(segment.value)
                is WeftLinkSegment.Parameter -> append('{').append(segment.name).append('}')
            }
            append('/')
        }
        if (requiredQuery.isNotEmpty()) {
            append('?')
            append(requiredQuery.sorted().joinToString("&"))
        }
    }
}

/**
 * The values one link bound to a pattern's parameters.
 *
 * A typed accessor returns `null` when the parameter is absent, so a feature reads
 * `params.int("id")?.let(::RecordDetailRoute)` and never has to catch an exception from outside
 * input. A typed parameter whose value does not convert never reaches this object: the resolver
 * rejects the link before it calls the feature's route builder.
 */
public class WeftLinkParameters internal constructor(
    private val path: Map<String, String>,
    private val query: Map<String, List<String>>,
) {
    /** The bound path parameter [name]. */
    public fun string(name: String): String? = path[name]

    /** The bound [name] as an `Int`, or `null` when it is absent or out of range. */
    public fun int(name: String): Int? = path[name]?.toIntOrNull()

    /** The bound [name] as a `Long`, or `null` when it is absent or out of range. */
    public fun long(name: String): Long? = path[name]?.toLongOrNull()

    /** The bound [name] as a flag, or `null` when it is absent or not a flag literal. */
    public fun flag(name: String): Boolean? = path[name]?.toFlag()

    /** The first value of the query parameter [name]. */
    public fun query(name: String): String? = query[name]?.firstOrNull()

    /** Every value of the query parameter [name], in the link's order. */
    public fun queryAll(name: String): List<String> = query[name].orEmpty()

    /** Every bound path parameter, for logging and diagnostics. */
    public fun pathParameters(): Map<String, String> = path

    /** Every query parameter, for logging and diagnostics. */
    public fun queryParameters(): Map<String, List<String>> = query

    override fun toString(): String = "WeftLinkParameters(path=$path, query=$query)"
}

/** Reads a flag literal; a value outside the grammar is invalid, not false. */
internal fun String.toFlag(): Boolean? = when (lowercase()) {
    "true", "1" -> true
    "false", "0" -> false
    else -> null
}

/**
 * Whether [link] has this pattern's scheme, host, path length, and literals.
 *
 * Typed parameter conversion and the required query keys are not part of the path shape, so a link
 * with a non-numeric id is reported as an invalid parameter and one without a required query key as
 * [WeftDeepLinkMiss.QueryRequired], instead of both reading as a path mismatch.
 */
internal fun WeftLinkPattern.matchesPath(link: WeftLink): Boolean {
    if (!scheme.equals(link.scheme, ignoreCase = true) && !isHttpFamilyMatch(link.scheme)) return false
    if (host == null) {
        if (link.host != null) return false
    } else if (!host.equals(link.host, ignoreCase = true)) {
        return false
    }
    if (link.path.size != path.size) return false
    for (index in path.indices) {
        val segment = path[index]
        if (segment is WeftLinkSegment.Literal && segment.value != link.path[index]) return false
    }
    return true
}

/** Whether [link] carries every query key this pattern requires. */
internal fun WeftLinkPattern.matchesQuery(link: WeftLink): Boolean =
    link.query.keys.containsAll(requiredQuery)

/** Whether [link] matches this pattern's shape, required query keys included. */
internal fun WeftLinkPattern.matchesShape(link: WeftLink): Boolean =
    matchesPath(link) && matchesQuery(link)

/** The first typed parameter whose value does not convert for [link], or `null` when all convert. */
internal fun WeftLinkPattern.firstInvalidParameter(link: WeftLink): String? {
    if (link.path.size != path.size) return null
    for (index in path.indices) {
        val segment = path[index]
        if (segment !is WeftLinkSegment.Parameter) continue
        val value = link.path[index]
        val converted = when (segment.type) {
            WeftLinkParameterType.Text -> true
            WeftLinkParameterType.Integer -> value.toIntOrNull() != null
            WeftLinkParameterType.Long -> value.toLongOrNull() != null
            WeftLinkParameterType.Flag -> value.toFlag() != null
        }
        if (!converted) return segment.name
    }
    return null
}

/**
 * Binds [link] to this pattern, or returns `null` when the link does not have this shape.
 *
 * Path length, literals, and required query keys decide the shape; a typed parameter that does not
 * convert is reported separately by [firstInvalidParameter], so this function returns the binding
 * only when every value converted.
 */
internal fun WeftLinkPattern.bind(link: WeftLink): WeftLinkParameters? {
    if (!matchesShape(link)) return null
    val bound = LinkedHashMap<String, String>(path.size)
    for (index in path.indices) {
        val segment = path[index]
        if (segment !is WeftLinkSegment.Parameter) continue
        val value = link.path[index]
        val converted = when (segment.type) {
            WeftLinkParameterType.Text -> value
            WeftLinkParameterType.Integer -> value.toIntOrNull()?.toString() ?: return null
            WeftLinkParameterType.Long -> value.toLongOrNull()?.toString() ?: return null
            WeftLinkParameterType.Flag -> value.toFlag()?.toString() ?: return null
        }
        bound[segment.name] = converted
    }
    return WeftLinkParameters(path = bound, query = link.query)
}

/**
 * Whether this pattern looks like a universal link, so an `http` link may match an `https` pattern.
 *
 * The resolver applies the same rule when it decides which patterns an `http(s)` link may consult.
 */
internal fun WeftLinkPattern.isHttpsPattern(): Boolean = scheme.equals("https", ignoreCase = true)

private fun WeftLinkPattern.isHttpFamilyMatch(linkScheme: String): Boolean =
    isHttpsPattern() && linkScheme.equals("http", ignoreCase = true)
