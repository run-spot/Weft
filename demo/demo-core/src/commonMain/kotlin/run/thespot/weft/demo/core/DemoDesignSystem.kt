package run.thespot.weft.demo.core

import run.thespot.weft.core.WeftPlugin
import run.thespot.weft.core.designsystem.WeftDesignSystem
import run.thespot.weft.core.designsystem.WeftDesignSystemConfig
import run.thespot.weft.designsystem.material3.Material3DesignSystem
import run.thespot.weft.designsystem.miuix.MiuixDesignSystem
import run.thespot.weft.designsystem.montage.MontageDesignSystem

/**
 * The design systems the demo can install, one per published leaf.
 *
 * A Weft runtime accepts exactly one design system, so the app installs
 * [DemoSession.designSystem]'s [plugin] and rebuilds the runtime when the choice changes. Every
 * screen is written against the `Weft*` components, so the whole app - not only the design-system
 * page - changes its look.
 */
public enum class DemoDesignSystem(
    /** Leaf identifier, matching `WeftDesignSystem.id`. */
    public val id: String,
    /** Label shown in the switcher. */
    public val label: String,
    /** One-line description shown in the switcher. */
    public val note: String,
    /** The plugin object the app installs for this choice. */
    public val plugin: WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem>,
) {
    Montage(
        id = "montage",
        label = "Montage KMP",
        note = "Wanted's design system: solid, outlined and text buttons plus its own text field.",
        plugin = MontageDesignSystem,
    ),
    Material3(
        id = "material3",
        label = "Material 3",
        note = "Compose Multiplatform Material 3 mapped onto the Weft tokens.",
        plugin = Material3DesignSystem,
    ),
    Miuix(
        id = "miuix",
        label = "MIUIX",
        note = "MIUI-flavoured components and an iOS-friendly type scale.",
        plugin = MiuixDesignSystem,
    ),
    ;

    public companion object {
        /** The choice with [id], or `null` when no leaf uses it. */
        public fun fromId(id: String): DemoDesignSystem? = entries.firstOrNull { it.id == id }
    }
}
