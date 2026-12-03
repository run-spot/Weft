package run.thespot.weft.designsystem.montage.koin

import org.koin.core.annotation.Single
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution
import run.thespot.weft.designsystem.montage.MontageDesignSystem

/**
 * Koin contribution for the Montage design system.
 *
 * A design system needs no credential, so it registers with its defaults. The application still
 * installs exactly one design-system contribution; installing a second one fails with
 * `DuplicateWeftPluginException`.
 */
@Single
public class MontageDesignSystemWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(MontageDesignSystem)
    }
}
