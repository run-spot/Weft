package run.thespot.weft.core.designsystem

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/**
 * Whether the bar this composition draws belongs to a scene that is leaving the screen.
 *
 * A screen normally draws its own bar inside its own scaffold, so a navigation host composes two
 * bars while one scene replaces another. A leaf that draws its bar as a platform view above the
 * Compose canvas — the iOS 26 glass bars, which live in a `UIKitView` — takes no draw-stage
 * transform from that transition, so without this the outgoing bar would stay in place, at full
 * opacity, over the incoming one.
 *
 * The navigation host sets it for the entries of a scene that is animating out, and a bar that reads
 * `true` leaves with its scene instead of waiting for it. It is `false` everywhere else: a bar
 * outside a navigation host, or a screen that is not animating, draws exactly as before.
 */
public val LocalWeftBarLeavingScene: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
