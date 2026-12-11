package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.SinglePaneSceneStrategy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * How a route marked with [WeftSheetSceneStrategy.sheet] is presented: as a sheet over the entry it
 * was pushed from, with the entry itself left on the back stack.
 *
 * The scene calculation is a pure function of the entry list, so the tests call it directly instead of
 * rendering a display: what they pin down is which entries the sheet scene owns, which ones stay
 * underneath, and when the strategy declines to take the entries at all.
 */
class WeftSheetSceneStrategyTest {
    private val home: NavKey = TestRoute("home")
    private val filters: NavKey = TestRoute("filters")

    private fun entry(key: NavKey, sheet: Boolean = false): NavEntry<NavKey> =
        if (sheet) {
            NavEntry(key, metadata = WeftSheetSceneStrategy.sheet()) {}
        } else {
            NavEntry(key) {}
        }

    @Test
    fun theTopEntryMarkedAsASheetBecomesAnOverlayScene() {
        val surface = entry(home)
        val sheet = entry(filters, sheet = true)

        val scene = calculate(listOf(surface, sheet))

        assertTrue(scene is OverlayScene<*>, "a sheet is drawn over the scene below it")
        assertEquals(listOf(sheet), scene.entries, "the scene owns only the sheet entry")
        assertEquals(
            listOf(surface),
            scene.overlaidEntries,
            "the screen the sheet was pushed from stays underneath",
        )
        assertEquals(listOf(surface), scene.previousEntries)
        assertEquals(sheet.contentKey, scene.key)
    }

    @Test
    fun anEntryWithoutSheetMetadataKeepsThePlainScene() {
        val scene = calculate(listOf(entry(home), entry(filters)))

        assertNull(scene, "an ordinary route is left to the next strategy")
    }

    @Test
    fun onlyTheTopEntryDecides() {
        val markedLower = entry(home, sheet = true)
        val plainTop = entry(filters)

        val scene = calculate(listOf(markedLower, plainTop))

        assertNull(scene, "a sheet route below the top does not present the top route as a sheet")
    }

    @Test
    fun anEmptyBackStackHasNoScene() {
        assertNull(calculate(emptyList()))
    }

    @Test
    fun theSheetEntryCarriesItsOptions() {
        val sheet = NavEntry(
            filters,
            metadata = WeftSheetSceneStrategy.sheet(WeftSheetOptions(dismissOnBack = false)),
        ) {}
        val surface = entry(home)

        val scene = calculate(listOf(surface, sheet))

        assertEquals(listOf(sheet), scene?.entries)
    }

    @Test
    fun theDefaultStrategiesPresentOneScreenAtATime() {
        val defaults = weftDefaultSceneStrategies()

        assertEquals(1, defaults.size)
        assertTrue(
            defaults.single() is SinglePaneSceneStrategy,
            "a host that names no strategy keeps drawing one screen, as before",
        )
    }

    private fun calculate(entries: List<NavEntry<NavKey>>): OverlayScene<NavKey>? =
        weftSheetScene(entries = entries, onBack = {}, sheet = { _, content -> content() })
            as? OverlayScene<NavKey>
}
