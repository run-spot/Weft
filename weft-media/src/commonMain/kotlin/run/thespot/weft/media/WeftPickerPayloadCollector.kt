package run.thespot.weft.media

/**
 * Collects one image payload per picked item and finishes exactly once.
 *
 * A platform picker hands each item back separately, and one item can fail to answer at all: an
 * iCloud-only photo whose download stalls never calls back, which used to leave the session in
 * [WeftMediaState.Processing] forever. The collector therefore has two ways to finish — [deliver]
 * when the last item answers, and [expire] when the caller's timeout runs out — and whichever
 * comes first wins. An answer that arrives after [expire] is dropped.
 *
 * The class holds no lock of its own: the caller serializes [deliver] and [expire], because the
 * platform may call back on its own queues. The iOS launcher guards both calls with an `NSLock`.
 */
internal class WeftPickerPayloadCollector(expected: Int) {
    init {
        require(expected > 0) { "expected must be positive, was $expected" }
    }

    private val payloads = arrayOfNulls<ByteArray>(expected)
    private val arrived = BooleanArray(expected)
    private var remaining = expected
    private var finished = false

    /**
     * Records the payload of the item at [index].
     *
     * @param index the item's position in the picker's selection, in picker order.
     * @param bytes the item's bytes, or `null` when the platform reported that it could not load
     *   the item.
     * @return the complete set once every item has answered, otherwise `null`. A second answer for
     *   the same item, an index outside the selection, and any call after the collection finished
     *   are ignored.
     */
    fun deliver(index: Int, bytes: ByteArray?): WeftPickerPayloads? {
        if (finished || index !in arrived.indices || arrived[index]) return null
        arrived[index] = true
        payloads[index] = bytes
        remaining -= 1
        return if (remaining == 0) finish(timedOut = false) else null
    }

    /**
     * Ends the collection with whatever has arrived, so a stalled item cannot hang the request.
     *
     * @return the payloads with `null` for every item that never answered, or `null` when the
     *   collection already finished.
     */
    fun expire(): WeftPickerPayloads? = if (finished) null else finish(timedOut = true)

    private fun finish(timedOut: Boolean): WeftPickerPayloads {
        finished = true
        return WeftPickerPayloads(payloads = payloads.toList(), timedOut = timedOut)
    }
}

/** The payloads a [WeftPickerPayloadCollector] finished with. */
internal class WeftPickerPayloads(
    /**
     * One entry per picked item, in picker order. An item that never answered, or that the platform
     * could not load, is `null`.
     */
    val payloads: List<ByteArray?>,
    /** Whether [WeftPickerPayloadCollector.expire] ended the collection before every item answered. */
    val timedOut: Boolean,
)
