package run.thespot.weft.demo.core

import androidx.compose.runtime.Composable

/**
 * One capability demo, contributed by the feature module that owns it.
 *
 * A demo feature module registers its implementation with Koin
 * (`@Single(binds = [WeftDemoEntry::class])`). The demo app asks Koin for every binding with
 * `getAll<WeftDemoEntry>()` and lists them without naming a single feature module, so adding a
 * capability demo means adding one module and one line in the app's module list.
 *
 * Each concrete implementation keeps its own Koin binding key (`@Single(binds = [...])` is a
 * secondary binding), which is what `WeftDiAnalyzer`'s `SHARED_BINDING_OVERWRITE` rule expects for
 * several implementations of one shared contract.
 */
public interface WeftDemoEntry {
    /** Stable identifier, also the route argument of the detail screen. */
    public val id: String

    /** List title. */
    public val title: String

    /** One-line description of what the demo proves. */
    public val subtitle: String

    /** Short capability tag shown on the list card, for example `UI` or `MAP`. */
    public val badge: String

    /** Ascending sort key for the list. */
    public val order: Int

    /** Draws the demo screen. [onBack] returns to the list. */
    @Composable
    public fun Content(onBack: () -> Unit)
}
