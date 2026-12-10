package run.thespot.weft.navigation

/**
 * How a host moves between scenes: the one switch the transition spike adds.
 *
 * [PlatformDefault] is what an app ships today — the 5% slide with a fade on push and pop, and
 * Navigation 3's own predictive pop on Apple platforms, which fades the incoming scene in while the
 * outgoing one scales down to 0.7.
 *
 * The other two exist to measure one risk. A glass bar is a platform view placed above the Compose
 * canvas, and Compose cannot give it a draw-stage transform (KT-69208), so while a scene animates
 * the bar it drew stays where it was, at full opacity. [FadeOnly] removes the slide and the scale,
 * so a bar that cannot follow its scene only has to fade with it; [Immediate] removes the motion
 * altogether, which is the cheapest way to show that an overlap belongs to the transition and not to
 * the bar.
 *
 * The mode is a spike instrument, not a product setting: a released app should name one motion and
 * delete the other two.
 */
public enum class WeftNavMotion {
    /** The shipped motion: slide and fade, and the platform's predictive pop. */
    PlatformDefault,

    /** A cross-fade only: no slide and no scale, on push, pop, and the predictive pop. */
    FadeOnly,

    /** No motion: the incoming scene is in place on its first frame. */
    Immediate,
}
