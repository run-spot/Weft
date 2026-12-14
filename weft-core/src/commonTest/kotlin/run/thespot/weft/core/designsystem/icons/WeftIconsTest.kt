package run.thespot.weft.core.designsystem.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import run.thespot.weft.core.designsystem.WeftNavItem
import run.thespot.weft.core.designsystem.WeftTopBarItem

/**
 * The shape of the built-in icon set: how many marks there are, the grid they share, the stroke they
 * draw, and the two that follow the layout's direction.
 *
 * A mark's geometry is checked by construction rather than here — every value is built by the one
 * `weftIcon` helper, which fixes the size, the stroke, the colour, and the fill — so these tests
 * guard the set's public surface: its size, its names, its tintability, and its identity across
 * recompositions.
 */
class WeftIconsTest {
    @Test
    fun theSetHasThirtySevenUniquelyNamedMarks() {
        assertEquals(37, allIcons.size)
        assertEquals(37, allIcons.values.map(ImageVector::name).toSet().size)
        assertEquals(37, allIcons.values.toSet().size)
    }

    @Test
    fun everyMarkIsATwentyFourDpSquareOnTheTwentyFourUnitGrid() {
        allIcons.forEach { (name, icon) ->
            assertEquals(24.dp, icon.defaultWidth, "$name width")
            assertEquals(24.dp, icon.defaultHeight, "$name height")
            assertEquals(24f, icon.viewportWidth, "$name viewport width")
            assertEquals(24f, icon.viewportHeight, "$name viewport height")
        }
    }

    @Test
    fun noMarkCarriesATokenColour() {
        // A colour baked into a vector cannot follow a theme, so the leaf tints the glyph itself.
        allIcons.forEach { (name, icon) ->
            assertEquals(Color.Unspecified, icon.tintColor, "$name tint")
        }
    }

    @Test
    fun onlyTheDirectionAwareMarksMirror() {
        val mirrored = allIcons.filterValues { it.autoMirror }.keys

        assertEquals(setOf("Back", "ChevronRight"), mirrored)
    }

    @Test
    fun aMarkKeepsItsIdentityAcrossReads() {
        // The values are lazy, so an app that reads one per recomposition gets the same instance and
        // Compose does not rebuild the vector.
        assertSame(WeftIcons.Home, WeftIcons.Home)
        assertSame(WeftIcons.Loading, WeftIcons.Loading)
    }

    @Test
    fun marksFillTheNavigationAndTopBarSlots() {
        // The contract already types both slots as `ImageVector`; this proves the set fits them.
        val destination = WeftNavItem(label = "Home", icon = WeftIcons.Home)
        val control = WeftTopBarItem(WeftIcons.Back, "Back", onClick = {})

        assertEquals(WeftIcons.Home, destination.icon)
        assertEquals(WeftIcons.Back, control.icon)
        assertTrue(control.enabled)
        assertFalse(destination.icon.autoMirror)
    }

    private companion object {
        val allIcons: Map<String, ImageVector> = mapOf(
            "Home" to WeftIcons.Home,
            "Search" to WeftIcons.Search,
            "Settings" to WeftIcons.Settings,
            "Menu" to WeftIcons.Menu,
            "Back" to WeftIcons.Back,
            "ChevronRight" to WeftIcons.ChevronRight,
            "ChevronDown" to WeftIcons.ChevronDown,
            "Close" to WeftIcons.Close,
            "More" to WeftIcons.More,
            "Add" to WeftIcons.Add,
            "Remove" to WeftIcons.Remove,
            "Check" to WeftIcons.Check,
            "Edit" to WeftIcons.Edit,
            "Delete" to WeftIcons.Delete,
            "Share" to WeftIcons.Share,
            "Download" to WeftIcons.Download,
            "Upload" to WeftIcons.Upload,
            "Refresh" to WeftIcons.Refresh,
            "Filter" to WeftIcons.Filter,
            "Person" to WeftIcons.Person,
            "People" to WeftIcons.People,
            "Heart" to WeftIcons.Heart,
            "Star" to WeftIcons.Star,
            "Bookmark" to WeftIcons.Bookmark,
            "Bell" to WeftIcons.Bell,
            "Calendar" to WeftIcons.Calendar,
            "Clock" to WeftIcons.Clock,
            "Camera" to WeftIcons.Camera,
            "Image" to WeftIcons.Image,
            "Play" to WeftIcons.Play,
            "Pause" to WeftIcons.Pause,
            "Mic" to WeftIcons.Mic,
            "Info" to WeftIcons.Info,
            "Warning" to WeftIcons.Warning,
            "Error" to WeftIcons.Error,
            "Success" to WeftIcons.Success,
            "Loading" to WeftIcons.Loading,
        )
    }
}
