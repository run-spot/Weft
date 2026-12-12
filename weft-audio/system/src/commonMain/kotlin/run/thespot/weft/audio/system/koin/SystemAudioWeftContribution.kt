package run.thespot.weft.audio.system.koin

import org.koin.core.annotation.Single
import run.thespot.weft.audio.system.SystemAudio
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution

/**
 * Koin contribution for the system audio capability.
 *
 * The leaf needs no app key: the contribution only installs its engine, and another audio engine in
 * the same graph still fails the core duplicate-plugin check.
 */
@Single
public class SystemAudioWeftContribution : WeftContribution {
    /** Installs this engine through the shared config so Weft keeps one audio engine per runtime. */
    public override fun install(config: WeftConfig) {
        config.install(SystemAudio)
    }
}
