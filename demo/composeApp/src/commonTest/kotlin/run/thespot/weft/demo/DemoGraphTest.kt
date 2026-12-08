package run.thespot.weft.demo

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import run.thespot.weft.demo.core.WeftDemoEntry
import run.thespot.weft.navigation.WeftNavEntry

/**
 * Starts the Koin graph the app starts and proves the registration path end to end.
 *
 * The demo's central claim is that the shell discovers its screens: each feature module binds
 * `WeftDemoEntry` in its own Koin module, and `DemoAppKoinModule` aggregates those modules with
 * `@Module(includes = [...])`. A compilation cannot prove that a component scan reached the
 * definitions, so this test resolves the real graph and fails if a module was dropped, overwritten,
 * or never scanned.
 */
class DemoGraphTest {
    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun everyFeatureModuleContributesItsDemoEntry() {
        val koin = startKoin { modules(DemoAppKoinModule().module()) }.koin

        val entries = koin.getAll<WeftDemoEntry>()
        val ids = entries.map { it.id }.sorted()

        assertEquals(
            listOf(
                "ads",
                "billing",
                "biometrics",
                "design-system",
                "game-bevy",
                "map",
                "media",
                "navigation",
                "platform",
                "push",
                "sensors",
                "webview",
            ),
            ids,
        )
        assertEquals(
            ids.size,
            ids.distinct().size,
            "Two demo features bound the same id, so the catalog would show a duplicate.",
        )
        assertEquals(
            entries.size,
            entries.map { it.order }.toSet().size,
            "Two demos share a sort key, so their catalog order would be ambiguous.",
        )
    }

    @Test
    fun appNavEntryResolvesWithTheCollectedDemos() {
        val koin = startKoin { modules(DemoAppKoinModule().module()) }.koin

        val navEntries = koin.getAll<WeftNavEntry>()

        assertTrue(navEntries.isNotEmpty(), "The app must contribute at least one navigation entry.")
        assertTrue(
            navEntries.all { it.routes.isNotEmpty() },
            "Every WeftNavEntry contributes the routes the host registers.",
        )
    }
}
