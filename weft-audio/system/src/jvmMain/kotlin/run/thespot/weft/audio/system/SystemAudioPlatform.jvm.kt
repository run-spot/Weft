package run.thespot.weft.audio.system

/**
 * A future Desktop leaf can use `javax.sound.sampled` Clip or SourceDataLine for WAV and AIFF;
 * the JDK has no MP3 or OGG decoder.
 */
internal actual val weftAudioPlatformName: String = "Desktop JVM"

internal actual fun createAudioBackend(config: SystemAudioConfig): AudioBackend? = null
