package run.thespot.weft.audio.system

/**
 * A future iOS leaf can use AVAudioEngine or AVAudioPlayer with AVAudioSession `.ambient` so the
 * ring and silent switch remain honoured.
 */
internal actual val weftAudioPlatformName: String = "iOS"

internal actual fun createAudioBackend(config: SystemAudioConfig): AudioBackend? = null
