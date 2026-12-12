package run.thespot.weft.audio.system

import run.thespot.weft.core.audio.WeftAudioCue

/** Platform voice controls hidden from the provider-neutral audio contract. */
internal interface AudioVoice {
    fun setGain(gain: Float)

    fun setRate(rate: Float)

    fun stop()
}

/** Lifecycle callbacks that let a platform backend report host and focus changes. */
internal interface AudioBackendHost {
    fun onInterrupted(reason: String)

    fun onWentToBackground()

    fun onReturnedToForeground()
}

/** Platform player operations used by the shared mixer and engine. */
internal interface AudioBackend {
    fun attach(host: AudioBackendHost)

    fun open(cue: WeftAudioCue, gain: Float, onStarted: () -> Unit, onFailed: (String) -> Unit): AudioVoice

    fun dispose()
}

/** Creates a target player, or returns `null` when this target has no runtime in this leaf. */
internal expect fun createAudioBackend(config: SystemAudioConfig): AudioBackend?

/** Name used in target-specific unavailable and playback failure messages. */
internal expect val weftAudioPlatformName: String

/** Explains why this target needs a different engine leaf for audio playback. */
internal fun unavailableAudioReason(platform: String): String =
    "$platform has no runtime in weft-audio-system, which implements Android only; another audio leaf " +
        "is needed to play audio on this platform."

/** Explains why Android needs its application context before an engine is installed. */
internal fun androidAudioInitializationReason(): String =
    "Android audio is unavailable because initializeWeftAudio(context) was not called. Call it in " +
        "Application.onCreate before building the Weft runtime."
