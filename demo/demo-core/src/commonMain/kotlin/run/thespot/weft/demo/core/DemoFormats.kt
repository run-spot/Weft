package run.thespot.weft.demo.core

import kotlin.math.roundToLong

/**
 * The number formats the demo's value rows print.
 *
 * A readout is a number a reviewer scans rather than reads, so the demo prints it the way a Korean
 * app does: grouped digits, the unit next to the number, and pixels joined by `×` instead of a bare
 * `x` that reads as a variable. The design system has no formatting helper, so the demo owns this
 * one file instead of each screen inventing its own `toString()`. `WeftTextRole.Amount` gives a
 * number the design system draws itself - a price, a balance - tabular figures; a value row keeps
 * `Label`, because a readout sits under its label instead of standing as the card's amount.
 */

/** `1,048,576 B (1.0 MB)`, or `512 B` under a kilobyte. */
public fun formatBytes(bytes: Long): String {
    val exact = "${formatCount(bytes)} B"
    return when {
        bytes < 1024L -> exact
        bytes < 1024L * 1024L -> "$exact (${oneDecimal(bytes / 1024.0)} KB)"
        else -> "$exact (${oneDecimal(bytes / (1024.0 * 1024.0))} MB)"
    }
}

/** `4032 × 3024`, the size of a bitmap without its unit attached to one of the two numbers. */
public fun formatPixels(width: Int, height: Int): String = "$width × $height"

/**
 * `12:34:56 UTC`, the time of day an epoch-millisecond reading was taken at.
 *
 * A sensor reports epoch milliseconds, which reads as a number nobody can place. `commonMain` has no
 * date formatter and a local clock would need one `expect` per platform, so this prints the time of
 * day in UTC and says so, instead of passing off a UTC hour as the phone's clock.
 */
public fun formatClockUtc(epochMillis: Long): String {
    val millisPerDay = 86_400_000L
    val millisOfDay = ((epochMillis % millisPerDay) + millisPerDay) % millisPerDay
    val secondOfDay = millisOfDay / 1000L
    return "${twoDigits(secondOfDay / 3600L)}:${twoDigits((secondOfDay % 3600L) / 60L)}:" +
        "${twoDigits(secondOfDay % 60L)} UTC"
}

/** `1048576` as `1,048,576`; the separator is a comma in every design system the demo installs. */
internal fun formatCount(value: Long): String {
    val digits = value.toString()
    val negative = digits.startsWith('-')
    val body = if (negative) digits.substring(1) else digits
    val grouped = body.reversed().chunked(3).joinToString(",").reversed()
    return if (negative) "-$grouped" else grouped
}

/** One decimal place without a platform formatter, which `commonMain` does not have. */
private fun oneDecimal(value: Double): String {
    val tenths = (value * 10.0).roundToLong()
    return "${tenths / 10L}.${tenths % 10L}"
}

/** A clock field of two digits: `07`, `59`. */
private fun twoDigits(value: Long): String = if (value < 10L) "0$value" else value.toString()
