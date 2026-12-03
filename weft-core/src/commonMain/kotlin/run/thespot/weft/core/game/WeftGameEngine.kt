package run.thespot.weft.core.game

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A provider's composable renderer for the shared game contract.
 *
 * The renderer receives the controller it must drive and the space the surface may use. It is a
 * function value rather than an abstract composable member: Kotlin/Native cannot dispatch an
 * abstract composable, and the map capability already relies on the same shape.
 */
public typealias WeftGameRenderer = @Composable (
    controller: WeftGameController,
    modifier: Modifier,
) -> Unit

/**
 * Provider-neutral game-engine capability exposed through the Weft plugin registry.
 *
 * A game engine is a capability, not a service: an app installs exactly one, and every screen that
 * shows a game resolves it from [run.thespot.weft.core.LocalWeft]. Implementations declare
 * [run.thespot.weft.core.WeftPlugin.type] as `WeftGameEngine::class` (the [WeftGamePlugin] base
 * class does this), so installing a second engine fails with
 * [run.thespot.weft.core.DuplicateWeftPluginException] instead of silently rendering one engine's
 * surface with another engine's runtime.
 *
 * The interface deliberately exposes no engine SDK type: it names a stable [id], a display name, a
 * controller factory, and a renderer. Everything platform-specific stays inside the implementing
 * module.
 */
public interface WeftGameEngine {
    /** Stable identifier used by the harness and diagnostics, for example `unity`. */
    public val id: String

    /** Human-readable engine name shown in diagnostics, for example `Unity`. */
    public val displayName: String

    /**
     * Creates the controller a game screen drives.
     *
     * The returned controller starts in the state this engine reaches on the current platform. An
     * engine without a runtime for the target, such as Unity on Desktop JVM, returns a controller
     * in [WeftGameState.Unsupported] so shared screens still compose and can explain the missing
     * runtime.
     */
    public fun createController(): WeftGameController

    /** Renderer that draws this engine's surface for [WeftGameView]. */
    public val renderer: WeftGameRenderer
}
