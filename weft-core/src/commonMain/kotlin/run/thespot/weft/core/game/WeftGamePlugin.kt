package run.thespot.weft.core.game

import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftPlugin
import kotlin.reflect.KClass

/**
 * Base class for a game-engine plugin.
 *
 * It fixes the two things every engine implementation must agree on: the plugin is installed under
 * [WeftGameEngine]::class, so one runtime holds at most one engine, and its install hook binds
 * nothing beyond the registry entry that the core already built. An implementation supplies its
 * configuration type, its [pluginName], and [prepare]:
 *
 * ```kotlin
 * val weft = Weft {
 *     install(UnityGame) {
 *         autoPauseOnBackground = true
 *     }
 * }
 * ```
 *
 * A capability module can also publish a `WeftContribution` that performs the same install, which
 * keeps a multi-module app's composition root out of provider names.
 *
 * @param TConfig configuration type of the engine, applied before the engine is prepared.
 */
public abstract class WeftGamePlugin<TConfig : Any> : WeftPlugin<TConfig, WeftGameEngine> {
    /** Every game engine occupies the single [WeftGameEngine] slot. */
    final override val type: KClass<WeftGameEngine> = WeftGameEngine::class

    /**
     * The engine is already registered by the core when this hook runs; there is no second place
     * to publish it.
     */
    final override fun install(plugin: WeftGameEngine, scope: Weft): Unit = Unit
}
