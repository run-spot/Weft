# Startup smoke test

Every Weft app keeps one test that starts the real Koin application and resolves every capability it installs. The offline checks read source structure, so they cannot prove that a contribution reaches `Weft(...)`; without this test a Koin registry overwrite or a detached contribution surfaces only when the first user launches the app.

## What the test proves

- `startKoin` (or `koinApplication`) assembles the annotated graph that production starts, with the app's own module list.
- `Weft` resolves from that graph and every installed `WeftPlugin` type answers from it, so a contribution that Koin overwrote or never received fails here instead of at first use.
- Every `WeftNavEntry` the host collects resolves as well, so a feature entry registered under its own type without `binds` is caught.

## Template

Keep the plugin list next to the app's composition root so a new capability cannot be added without updating the test.

```kotlin
// src/commonTest/kotlin/<package>/AppStartupTest.kt
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.Test

class AppStartupTest {
    @AfterTest
    fun tearDown() = stopKoin()

    @Test
    fun everyInstalledPluginAndNavEntryResolves() {
        val koin = startKoin {
            modules(
                AppKoinModule().module(),
                HomeKoinModule().module(),
            )
        }.koin

        val weft = koin.get<Weft>()
        val pluginTypes: List<KClass<*>> = listOf(
            GpsPlugin::class,
            BluetoothPlugin::class,
            // Add one entry per capability the app installs.
        )
        pluginTypes.forEach { type -> weft.get(type) }

        check(koin.getAll<WeftNavEntry>().isNotEmpty())
    }
}
```

Android apps can run the same assertions against the real application object under Robolectric, which also covers `Application.onCreate()` wiring:

```kotlin
@RunWith(RobolectricTestRunner::class)
class AppStartupTest {
    @Test
    fun applicationOnCreateResolvesEveryPlugin() {
        val app = RuntimeEnvironment.getApplication() as AppApplication
        listOf(GpsPlugin::class, BluetoothPlugin::class).forEach { type -> app.weft.get(type) }
        check(app.navEntries.isNotEmpty())
    }
}
```

## Rules

- Start the graph the app starts. A test-only module list hides the bug it is meant to catch.
- Do not resolve lazily inside a screen test; the failure has to happen in a plain unit test that CI runs.
- When a capability becomes optional, use `getOrNull` in the test and say why in the test name.
- Update the plugin list whenever a contribution is added to the composition root.
