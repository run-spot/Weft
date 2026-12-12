package run.thespot.weft.audio.system

import run.thespot.weft.core.audio.WeftAudioBus

/** Configuration for the framework-backed audio engine. */
public class SystemAudioConfig {
    /** Maximum concurrent voices; the engine clamps this value to `1..64` when applying it. */
    public var maxVoices: Int = 24

    /** Default interface feedback volume; values clamp to `0f..1f` and non-finite values use `1f`. */
    public var uiGain: Float = 1f

    /** Default sound effect volume; values clamp to `0f..1f` and non-finite values use `1f`. */
    public var sfxGain: Float = 1f

    /** Default soundtrack volume; values clamp to `0f..1f` and non-finite values use `0.7f`. */
    public var musicGain: Float = 0.7f

    /** Default speech volume; values clamp to `0f..1f` and non-finite values use `1f`. */
    public var voiceGain: Float = 1f

    /** Pause playback when Android reports that the host app has left the foreground. */
    public var autoSuspendOnBackground: Boolean = true

    /** Request Android audio focus while at least one soundtrack voice is playing. */
    public var requestAudioFocus: Boolean = true

    /** Bus defaults after clamping and replacement of non-finite values with their defaults. */
    internal fun resolvedBusGains(): Map<WeftAudioBus, Float> = mapOf(
        WeftAudioBus.Ui to resolveGain(uiGain, DEFAULT_UI_GAIN),
        WeftAudioBus.Sfx to resolveGain(sfxGain, DEFAULT_SFX_GAIN),
        WeftAudioBus.Music to resolveGain(musicGain, DEFAULT_MUSIC_GAIN),
        WeftAudioBus.Voice to resolveGain(voiceGain, DEFAULT_VOICE_GAIN),
    )

    /** Voice limit after restricting it to the range supported by Android's stream pool. */
    internal fun resolvedMaxVoices(): Int = maxVoices.coerceIn(MIN_VOICES, MAX_VOICES)

    private fun resolveGain(value: Float, default: Float): Float =
        if (value.isFinite()) value.coerceIn(MIN_GAIN, MAX_GAIN) else default

    private companion object {
        const val DEFAULT_UI_GAIN = 1f
        const val DEFAULT_SFX_GAIN = 1f
        const val DEFAULT_MUSIC_GAIN = 0.7f
        const val DEFAULT_VOICE_GAIN = 1f
        const val MIN_GAIN = 0f
        const val MAX_GAIN = 1f
        const val MIN_VOICES = 1
        const val MAX_VOICES = 64
    }
}
