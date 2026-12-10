package run.thespot.weft.designsystem.montage

/**
 * How long a glass bar takes to fade out with a scene that is leaving.
 *
 * Short on purpose. The scene's own motion is a tween of 300 ms, so the outgoing bar is gone before
 * that motion is halfway and the incoming bar is never read through it. Zero would be a cut, which
 * the spike keeps as the [run.thespot.weft.navigation.WeftNavMotion.Immediate] motion; this is the
 * shortest fade that does not read as a flicker.
 */
internal const val WeftGlassBarSceneExitMillis: Int = 120
