package run.thespot.weft.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

/**
 * Marks a route as a bottom sheet and carries the options the presenting scene needs.
 *
 * @param dismissOnBack whether system back pops the sheet instead of the screen below it.
 */
@Immutable
public data class WeftSheetOptions(
    public val dismissOnBack: Boolean = true,
)

/**
 * The metadata key that marks a route as a sheet destination.
 *
 * It lives next to the strategy rather than inside its companion object because a type argument would
 * otherwise be needed to name it, and [WeftSheetSceneStrategy.sheet] is the only writer an app needs.
 */
public object WeftSheetMetadataKey : NavMetadataKey<WeftSheetOptions>

/**
 * Presents a route as a modal bottom sheet above the scene it was pushed from.
 *
 * A sheet is a destination, not a flag: pushing the route opens the sheet, popping it (back, the
 * scrim, or the sheet's own dismissal) closes it, and the entry stays on the back stack while it is
 * open. That is what keeps a sheet's state - the navigation host decorates every entry with a saved
 * state holder and a ViewModel store, so a text field, a scroll position, or a value held by a
 * ViewModel survives the sheet being dismissed and pushed again with the same route. It is also how a
 * screen gets back handling for free: the sheet scene routes system back to [SceneStrategyScope.onBack]
 * (which pops the sheet) instead of leaving it to the design system, whose Compose sheet does not
 * intercept back on its own.
 *
 * The sheet's chrome belongs to the installed design system, which `:weft-navigation` cannot reach,
 * so the caller supplies it once when the strategy is created:
 *
 * ```kotlin
 * val sheetStrategy = remember {
 *     WeftSheetSceneStrategy<NavKey>(sheet = { onDismiss, content ->
 *         WeftBottomSheet(visible = true, onDismissRequest = onDismiss) { content() }
 *     })
 * }
 * WeftNavHost(
 *     entries = entries,
 *     startRoute = CatalogRoute,
 *     sceneStrategies = listOf(sheetStrategy, SinglePaneSceneStrategy()),
 * )
 *
 * // Anywhere below the host, a feature opens a sheet by pushing a sheet route:
 * backStack.add(FiltersRoute)
 * ```
 *
 * Overlay strategies must come before the pane strategy in [WeftNavHost]'s list, the same ordering
 * Navigation 3 requires of `DialogSceneStrategy`.
 *
 * @param sheet draws the sheet surface around the entry's content and calls `onDismiss` when the
 *   reader dismisses it; the entry renders inside the content lambda it is given.
 */
public class WeftSheetSceneStrategy<T : Any>(
    private val sheet: @Composable (
        onDismiss: () -> Unit,
        content: @Composable () -> Unit,
    ) -> Unit,
) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? =
        weftSheetScene(entries = entries, onBack = onBack, sheet = sheet)

    public companion object {
        /**
         * Metadata that presents the entry it belongs to as a bottom sheet.
         *
         * @param options what the presenting scene should know about this sheet.
         */
        public fun sheet(options: WeftSheetOptions = WeftSheetOptions()): Map<String, Any> =
            metadata { put(WeftSheetMetadataKey, options) }
    }
}

/**
 * Calculates the sheet scene for [entries], or `null` when the top entry is not a sheet route.
 *
 * The strategy is a thin delegation to this function because Navigation 3 hands a strategy its scope
 * (and through it the back callback) only from inside a display, while the decision itself is a pure
 * function of the entries. Tests call it directly, and the one production caller passes the scope's
 * back callback through unchanged.
 */
internal fun <T : Any> weftSheetScene(
    entries: List<NavEntry<T>>,
    onBack: () -> Unit,
    sheet: @Composable (onDismiss: () -> Unit, content: @Composable () -> Unit) -> Unit,
): Scene<T>? {
    val sheetEntry = entries.lastOrNull() ?: return null
    // The metadata map is keyed by the key's type, and the runtime's `get` extension reads it.
    val options: WeftSheetOptions = sheetEntry.metadata.get(WeftSheetMetadataKey)
        ?: return null
    return WeftSheetScene(
        key = sheetEntry.contentKey,
        entry = sheetEntry,
        previousEntries = entries.dropLast(1),
        overlaidEntries = entries.dropLast(1),
        options = options,
        onBack = onBack,
        sheet = sheet,
    )
}

/**
 * An [OverlayScene] that draws one entry inside the caller's [WeftSheetSceneStrategy.sheet] surface.
 *
 * It is internal because a scene is only ever produced by its strategy; a screen names the route, not
 * the scene.
 */
private class WeftSheetScene<T : Any>(
    override val key: Any,
    private val entry: NavEntry<T>,
    override val previousEntries: List<NavEntry<T>>,
    override val overlaidEntries: List<NavEntry<T>>,
    private val options: WeftSheetOptions,
    private val onBack: () -> Unit,
    private val sheet: @Composable (
        onDismiss: () -> Unit,
        content: @Composable () -> Unit,
    ) -> Unit,
) : OverlayScene<T> {

    override val entries: List<NavEntry<T>> = listOf(entry)

    override val content: @Composable () -> Unit = {
        sheet(
            if (options.dismissOnBack) onBack else ({}),
        ) {
            entry.Content()
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as WeftSheetScene<*>

        return key == other.key &&
            entry == other.entry &&
            previousEntries == other.previousEntries &&
            overlaidEntries == other.overlaidEntries &&
            options == other.options
    }

    override fun hashCode(): Int {
        var result = key.hashCode()
        result = 31 * result + entry.hashCode()
        result = 31 * result + previousEntries.hashCode()
        result = 31 * result + overlaidEntries.hashCode()
        result = 31 * result + options.hashCode()
        return result
    }

    override fun toString(): String =
        "WeftSheetScene(key=$key, entry=$entry, options=$options)"
}
