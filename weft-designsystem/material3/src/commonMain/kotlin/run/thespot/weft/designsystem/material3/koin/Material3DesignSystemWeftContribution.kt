package run.thespot.weft.designsystem.material3.koin

import org.koin.core.annotation.Single
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution
import run.thespot.weft.designsystem.material3.Material3DesignSystem

/**
 * Koin contribution for the Material 3 design system.
 *
 * A design system needs no credential, so it registers with its defaults. Installing this
 * contribution beside another design-system contribution fails with
 * `DuplicateWeftPluginException`.
 */
@Single
public class Material3DesignSystemWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(Material3DesignSystem)
    }
}
