package run.thespot.weft.game.bevy.koin

import org.koin.core.annotation.Single
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution
import run.thespot.weft.game.bevy.BevyGame

/**
 * Koin contribution for the Bevy game capability.
 *
 * Bevy needs no credential or app key: the app packages the engine binary and the contribution only
 * installs the engine. An app that collects `WeftContribution` instances therefore gets Bevy without
 * naming it, and a second game engine in the same graph still fails the core duplicate-plugin check.
 */
@Single
public class BevyGameWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(BevyGame)
    }
}
