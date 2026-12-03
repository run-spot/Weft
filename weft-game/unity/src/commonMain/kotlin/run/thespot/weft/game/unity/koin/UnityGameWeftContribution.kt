package run.thespot.weft.game.unity.koin

import org.koin.core.annotation.Single
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution
import run.thespot.weft.game.unity.UnityGame

/**
 * Koin contribution for the Unity game capability.
 *
 * Unity needs no credential or app key, so the contribution only installs the engine. An app that
 * collects `WeftContribution` instances therefore gets Unity without naming it, and a second game
 * engine in the same graph still fails the core duplicate-plugin check.
 */
@Single
public class UnityGameWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(UnityGame)
    }
}
