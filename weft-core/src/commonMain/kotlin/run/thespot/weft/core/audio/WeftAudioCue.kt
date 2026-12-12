package run.thespot.weft.core.audio

/**
 * One sound to play: what, where it sits in the mix, and how it starts.
 *
 * A cue is a value, so a screen keeps cues as constants and hands the same one to the engine every
 * time a sound fires. [loop] turns the cue into a parameterised loop: the engine keeps it playing
 * and [WeftAudioHandle.update] moves its gain and rate while it runs, which is how an engine note
 * follows RPM and how a surface loop fades between road textures.
 *
 * ```kotlin
 * private val EngineIdle = WeftAudioCue(
 *     source = WeftAudioSource.Asset("audio/engine_idle.ogg"),
 *     bus = WeftAudioBus.Sfx,
 *     loop = true,
 * )
 *
 * val note = engine.play(EngineIdle)
 * // once per frame
 * note.update(WeftAudioParameters(gain = throttle, rate = rpm / IDLE_RPM))
 * ```
 *
 * @param source packaged asset or remote URL of the sound.
 * @param bus mixer bus the sound belongs to.
 * @param gain linear gain inside the bus, `0f` to [MAX_GAIN]. The engine multiplies it by the bus
 *   gain and by any active duck, so a cue never has to know about the mix around it.
 * @param rate playback rate: `1f` is the recorded speed, `2f` an octave up. Where a platform couples
 *   pitch to speed (every platform player does), the pitch follows the rate, which is what makes a
 *   loop usable as an engine note.
 * @param loop keep the sound playing until its handle is stopped. A loop is the cue a screen is
 *   expected to update; a one-shot ignores [WeftAudioHandle.update] after it starts.
 * @param fadeInMillis gain ramp when playback starts, `0` for an immediate start.
 * @param fadeOutMillis default ramp applied by [WeftAudioHandle.stop] when the caller names none.
 */
public data class WeftAudioCue(
    public val source: WeftAudioSource,
    public val bus: WeftAudioBus = WeftAudioBus.Sfx,
    public val gain: Float = 1f,
    public val rate: Float = 1f,
    public val loop: Boolean = false,
    public val fadeInMillis: Int = 0,
    public val fadeOutMillis: Int = 0,
) {
    init {
        require(gain.isFinite() && gain in 0f..MAX_GAIN) {
            "An audio cue gain must be between 0f and $MAX_GAIN, but was $gain."
        }
        require(rate.isFinite() && rate in MIN_RATE..MAX_RATE) {
            "An audio cue rate must be between $MIN_RATE and $MAX_RATE, but was $rate."
        }
        require(fadeInMillis >= 0) { "An audio fade-in must not be negative, but was $fadeInMillis." }
        require(fadeOutMillis >= 0) { "An audio fade-out must not be negative, but was $fadeOutMillis." }
    }

    public companion object {
        /** Slowest playback rate the contract accepts: two octaves down. */
        public const val MIN_RATE: Float = 0.25f

        /** Fastest playback rate the contract accepts: two octaves up. */
        public const val MAX_RATE: Float = 4f

        /** Highest gain a cue may ask for, leaving headroom above the recorded level. */
        public const val MAX_GAIN: Float = 2f

        /** One interface sound: a tap, a toggle, a confirmation. */
        public fun ui(source: WeftAudioSource): WeftAudioCue =
            WeftAudioCue(source = source, bus = WeftAudioBus.Ui)

        /** One effect: an impact, a pickup, a short notification. */
        public fun sfx(source: WeftAudioSource): WeftAudioCue =
            WeftAudioCue(source = source, bus = WeftAudioBus.Sfx)

        /** The soundtrack, looping until the screen stops it. */
        public fun music(source: WeftAudioSource): WeftAudioCue =
            WeftAudioCue(source = source, bus = WeftAudioBus.Music, loop = true)

        /** A loop a screen drives through [WeftAudioHandle.update], for example an engine note. */
        public fun loop(source: WeftAudioSource, bus: WeftAudioBus = WeftAudioBus.Sfx): WeftAudioCue =
            WeftAudioCue(source = source, bus = bus, loop = true)
    }
}

/**
 * Live values of a running loop.
 *
 * A loop reports only what a game actually modulates: how loud it is and how fast it runs. An engine
 * note is `gain = throttle`, `rate = rpm / idleRpm`; a surface loop is two cues whose gains
 * cross-fade; a siren is one cue whose rate sweeps. Anything else a sound might do - a filter, a
 * pitch bend independent of speed - is a different sound, not a parameter of this one.
 *
 * @param gain linear gain inside the cue's bus; the engine still applies the bus gain and duck.
 * @param rate playback rate, in the same range as [WeftAudioCue.rate].
 */
public data class WeftAudioParameters(
    public val gain: Float = 1f,
    public val rate: Float = 1f,
) {
    init {
        require(gain.isFinite() && gain in 0f..WeftAudioCue.MAX_GAIN) {
            "Loop gain must be between 0f and ${WeftAudioCue.MAX_GAIN}, but was $gain."
        }
        require(rate.isFinite() && rate in WeftAudioCue.MIN_RATE..WeftAudioCue.MAX_RATE) {
            "Loop rate must be between ${WeftAudioCue.MIN_RATE} and ${WeftAudioCue.MAX_RATE}, but was $rate."
        }
    }

    public companion object {
        /** A loop at its recorded level and speed. */
        public val Default: WeftAudioParameters = WeftAudioParameters()
    }
}
