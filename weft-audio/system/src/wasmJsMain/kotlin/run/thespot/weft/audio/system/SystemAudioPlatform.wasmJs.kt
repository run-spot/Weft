package run.thespot.weft.audio.system

/**
 * A future Web leaf can use WebAudio AudioContext and AudioBufferSourceNode, resume on a user
 * gesture, and suspend playback on `document.visibilitychange`.
 */
internal actual val weftAudioPlatformName: String = "Web"

internal actual fun createAudioBackend(config: SystemAudioConfig): AudioBackend? = null
