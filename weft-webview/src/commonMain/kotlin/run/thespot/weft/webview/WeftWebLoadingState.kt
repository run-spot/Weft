package run.thespot.weft.webview

/**
 * The load lifecycle a screen can show as a progress bar or a skeleton.
 *
 * The state moves `Initializing` → `Loading(progress)` → `Finished`. A new load returns it to
 * `Loading(0f)`, so a screen never keeps a stale progress bar after a navigation.
 */
public sealed interface WeftWebLoadingState {
    /** The platform view exists but has not reported its first load yet. */
    public data object Initializing : WeftWebLoadingState

    /**
     * A page is loading.
     *
     * @param progress completion in `0f..1f`. Platforms without a real progress signal report
     *   `0f` until the page finishes instead of inventing a value.
     */
    public data class Loading(public val progress: Float) : WeftWebLoadingState {
        init {
            require(progress in 0f..1f) { "progress must be in 0f..1f, was $progress" }
        }
    }

    /** The current page finished loading. */
    public data object Finished : WeftWebLoadingState
}
