package run.thespot.weft.demo.core

import run.thespot.weft.core.WeftConfig
import run.thespot.weft.game.bevy.BevyGame
import run.thespot.weft.game.unity.UnityGame

/**
 * The game engines the demo can install, one per published leaf.
 *
 * A Weft runtime accepts exactly one game engine, so the app installs
 * [DemoSession.gameEngine]'s [installer] and rebuilds the runtime when the choice changes - the same
 * shape the design-system switch uses. The installer is a configuration lambda rather than a typed
 * plugin reference because the two leaves have different configuration types.
 */
public enum class DemoGameEngine(
    /** Leaf identifier, matching `WeftGameEngine.id`. */
    public val id: String,
    /** Label shown in the switcher. */
    public val label: String,
    /** One-line description shown in the switcher. */
    public val note: String,
    /** Installation applied to the app's `Weft` configuration. */
    public val installer: WeftConfig.() -> Unit,
) {
    Unity(
        id = "unity",
        label = "Unity",
        note = "Reflective UnityPlayer on Android, UnityFramework on iOS, WebGL on Desktop and Web. Ships no player.",
        installer = { install(UnityGame) },
    ),
    Bevy(
        id = "bevy",
        label = "Bevy (Rust)",
        note = "A Bevy app on its own thread, presenting into an Android SurfaceView window. Android only in this demo.",
        installer = { install(BevyGame) },
    ),
    ;

    public companion object {
        /** The choice with [id], or `null` when no leaf uses it. */
        public fun fromId(id: String): DemoGameEngine? = entries.firstOrNull { it.id == id }
    }
}
