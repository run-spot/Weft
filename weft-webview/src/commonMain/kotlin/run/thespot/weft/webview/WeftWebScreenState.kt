package run.thespot.weft.webview

import run.thespot.weft.core.designsystem.WeftScreenState

/**
 * Maps a page load onto the screen state an overlay or skeleton binds to.
 *
 * The web-view leaf owns this mapping rather than `:weft-core`, because `:weft-webview` depends on
 * core and not the other way round: core cannot name a type it does not own. The web-view state
 * itself stays as it is — a page that reloads returns to `Loading`, which is a property of a
 * browser and not of a screen — and a screen that also shows other work composes the two models
 * through this mapping.
 */
public fun WeftWebLoadingState.toScreenState(): WeftScreenState = when (this) {
    WeftWebLoadingState.Initializing -> WeftScreenState.Loading()
    is WeftWebLoadingState.Loading -> WeftScreenState.Loading(progress)
    WeftWebLoadingState.Finished -> WeftScreenState.Ready
}
