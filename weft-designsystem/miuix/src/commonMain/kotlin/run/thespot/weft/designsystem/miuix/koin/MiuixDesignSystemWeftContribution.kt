package run.thespot.weft.designsystem.miuix.koin

import org.koin.core.annotation.Single
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution
import run.thespot.weft.designsystem.miuix.MiuixDesignSystem

/**
 * Koin contribution for the MIUIX design system.
 *
 * A design system needs no credential, so it registers with its defaults. Installing this
 * contribution beside another design-system contribution fails with
 * `DuplicateWeftPluginException`.
 */
@Single
public class MiuixDesignSystemWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(MiuixDesignSystem)
    }
}
