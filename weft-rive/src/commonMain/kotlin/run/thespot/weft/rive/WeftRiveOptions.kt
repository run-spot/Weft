package run.thespot.weft.rive

/**
 * How the artboard is scaled inside the surface.
 *
 * The values mirror the eight fit modes the Rive runtimes share: Android's `app.rive.Fit` sealed
 * class, iOS's `RiveRuntime.Fit`, and the browser's `Fit` enum carry the same set, so a screen picks
 * one and every target maps it locally instead of inheriting a vendor type.
 */
public enum class WeftRiveFit {
    /** Scale the artboard to fit inside the surface, keeping its aspect ratio. */
    Contain,

    /** Scale the artboard to cover the surface, keeping its aspect ratio and cropping the overhang. */
    Cover,

    /** Stretch the artboard to the surface, ignoring its aspect ratio. */
    Fill,

    /** Match the surface's width, keeping the artboard's aspect ratio. */
    FitWidth,

    /** Match the surface's height, keeping the artboard's aspect ratio. */
    FitHeight,

    /** Draw the artboard at its authored size without scaling. */
    None,

    /** Draw at the authored size, scaling down only when the artboard is larger than the surface. */
    ScaleDown,
}

/** Where the artboard sits inside the surface when the fit leaves spare room. */
public enum class WeftRiveAlignment {
    /** Centre the artboard on both axes. */
    Center,

    /** Top-left corner. */
    TopLeft,

    /** Top edge, centred horizontally. */
    TopCenter,

    /** Top-right corner. */
    TopRight,

    /** Left edge, centred vertically. */
    CenterLeft,

    /** Right edge, centred vertically. */
    CenterRight,

    /** Bottom-left corner. */
    BottomLeft,

    /** Bottom edge, centred horizontally. */
    BottomCenter,

    /** Bottom-right corner. */
    BottomRight,
}

/**
 * Which touches the Rive artboard receives.
 *
 * A Rive graphic can carry its own listeners - a button drawn inside the artboard - so the surface
 * has to say whether those taps win, share, or pass through to the Compose content underneath.
 */
public enum class WeftRiveTouch {
    /** The artboard consumes the touches it understands, so an ancestor gesture does not also run. */
    Rive,

    /** The artboard handles touches without consuming them, so a parent gesture still sees them. */
    Shared,

    /**
     * Touches reach the Compose content underneath and the artboard receives none.
     *
     * This is the mode for an animation drawn over a screen's own controls: a transparent surface
     * still hit-tests on iOS and in the browser unless the platform is told otherwise.
     */
    Passthrough,
}
