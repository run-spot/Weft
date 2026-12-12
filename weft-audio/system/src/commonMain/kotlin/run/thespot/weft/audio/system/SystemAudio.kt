package run.thespot.weft.audio.system

import run.thespot.weft.core.audio.WeftAudioEngine
import run.thespot.weft.core.audio.WeftAudioPlugin

/**
 * Android framework audio engine for cues packaged under the app's `src/main/assets/` folder.
 *
 * Install one engine per Weft runtime. Android apps call `initializeWeftAudio(context)` from
 * `Application.onCreate` before creating that runtime. Android plays packaged assets; iOS, Desktop
 * JVM, and Web compile the same composition root and report that another audio leaf is needed.
 */
public object SystemAudio : WeftAudioPlugin<SystemAudioConfig>() {
    /** Plugin name used in runtime diagnostics. */
    public override val pluginName: String = "SystemAudio"

    /** Builds the configured engine so the core registry can enforce the one-engine rule. */
    public override fun prepare(block: SystemAudioConfig.() -> Unit): WeftAudioEngine {
        val config = SystemAudioConfig().apply(block)
        return SystemAudioEngine(config, createAudioBackend(config))
    }
}
