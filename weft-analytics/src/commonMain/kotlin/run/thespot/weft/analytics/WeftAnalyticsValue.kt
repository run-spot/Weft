package run.thespot.weft.analytics

/**
 * One parameter, screen property, or user trait value.
 *
 * The four shapes are the ones Google Analytics and Crashlytics accept natively. Keeping them as a
 * closed set means an adapter never has to guess how to serialize a value, and the shared rule check
 * can apply provider limits (`100`-character strings, for example) before any provider sees it.
 *
 * Every provider adapter maps these onto its own types: a `Bundle` on Android, an `NSDictionary` on
 * iOS, a JavaScript object on the Web.
 */
public sealed interface WeftAnalyticsValue {
    /** A string value. */
    public data class Text(public val value: String) : WeftAnalyticsValue

    /** A whole number. Analytics providers surface this as an `int64` parameter. */
    public data class Integer(public val value: Long) : WeftAnalyticsValue

    /** A fractional number. */
    public data class Decimal(public val value: Double) : WeftAnalyticsValue

    /** A boolean. */
    public data class Flag(public val value: Boolean) : WeftAnalyticsValue

    public companion object {
        /** Wraps [value] as [Text]. */
        public fun of(value: String): WeftAnalyticsValue = Text(value)

        /** Wraps [value] as [Integer]. */
        public fun of(value: Long): WeftAnalyticsValue = Integer(value)

        /** Wraps [value] as [Integer]; analytics providers carry whole numbers as `int64`. */
        public fun of(value: Int): WeftAnalyticsValue = Integer(value.toLong())

        /** Wraps [value] as [Decimal]. */
        public fun of(value: Double): WeftAnalyticsValue = Decimal(value)

        /** Wraps [value] as [Flag]. */
        public fun of(value: Boolean): WeftAnalyticsValue = Flag(value)
    }
}

/**
 * The textual form of this value, for adapters whose API only takes strings (user properties, for
 * example). Round-tripping is not implied: [WeftAnalyticsValue.Integer] `7` and [Text] `"7"` both
 * become `"7"`.
 */
public fun WeftAnalyticsValue.asText(): String = when (this) {
    is WeftAnalyticsValue.Text -> value
    is WeftAnalyticsValue.Integer -> value.toString()
    is WeftAnalyticsValue.Decimal -> value.toString()
    is WeftAnalyticsValue.Flag -> value.toString()
}
