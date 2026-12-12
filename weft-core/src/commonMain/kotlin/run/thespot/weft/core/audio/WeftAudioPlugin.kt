package run.thespot.weft.core.audio

import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftPlugin
import kotlin.reflect.KClass

/**
 * Base class for an audio-engine plugin.
 *
 * It fixes the two things every implementation must agree on: the plugin is installed under
 * [WeftAudioEngine]::class, so one runtime holds at most one engine, and its install hook binds
 * nothing beyond the registry entry the core already built. An implementation supplies its
 * configuration type, its [pluginName], and [prepare]:
 *
 * ```kotlin
 * val weft = Weft {
 *     install(SystemAudio) {
 *         maxVoices = 24
 *     }
 * }
 * ```
 *
 * A capability module can also publish a `WeftContribution` that performs the same install, which
 * keeps a multi-module app's composition root out of provider names.
 *
 * @param TConfig configuration type of the engine, applied before the engine is prepared.
 */
public abstract class WeftAudioPlugin<TConfig : Any> : WeftPlugin<TConfig, WeftAudioEngine> {
    /** Every audio engine occupies the single [WeftAudioEngine] slot. */
    final override val type: KClass<WeftAudioEngine> = WeftAudioEngine::class

    /**
     * The engine is already registered by the core when this hook runs; there is no second place to
     * publish it.
     */
    final override fun install(plugin: WeftAudioEngine, scope: Weft): Unit = Unit
}
