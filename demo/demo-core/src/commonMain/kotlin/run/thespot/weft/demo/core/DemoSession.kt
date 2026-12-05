package run.thespot.weft.demo.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.koin.core.annotation.Single
import run.thespot.weft.core.designsystem.WeftSnackbarState

/**
 * App-level state shared by the catalog and every capability demo.
 *
 * The state lives above the navigation host so a demo screen can change something the app frame
 * owns - the installed design system, game engine or map provider, or the snackbar the scaffold
 * hosts - without reaching into another feature module.
 */
@Single
public class DemoSession {
    /** Feedback bar hosted by the app scaffold. */
    public val snackbar: WeftSnackbarState = WeftSnackbarState()

    /** Design system the app runtime installs. */
    public var designSystem: DemoDesignSystem by mutableStateOf(DemoDesignSystem.Montage)
        private set

    /** Game engine the app runtime installs. */
    public var gameEngine: DemoGameEngine by mutableStateOf(DemoGameEngine.Unity)
        private set

    /** Map provider the map page is configuring, whether or not it is installed. */
    public var mapProviderChoice: DemoMapProvider by mutableStateOf(DemoMapProvider.Kakao)
        private set

    /** Map provider installed into the app runtime, or `null` when the app has none. */
    public var mapProvider: DemoMapProvider? by mutableStateOf(null)
        private set

    /** Key the runtime installed [mapProvider] with, or blank when none is installed. */
    public var activeMapKey: String by mutableStateOf("")
        private set

    /** Last map error reported by the provider. */
    public var mapError: String? by mutableStateOf(null)
        private set

    // Each provider is configured with a different console key, so the typed value is kept per
    // provider: switching the choice back and forth does not overwrite the other key.
    private val typedMapKeys = mutableStateMapOf<String, String>()

    /** Key the user is typing for [mapProviderChoice]. */
    public val enteredMapKey: String
        get() = typedMapKeys[mapProviderChoice.id].orEmpty()

    /** Selects [value] as the installed design system; the app rebuilds its Weft runtime. */
    public fun selectDesignSystem(value: DemoDesignSystem) {
        designSystem = value
    }

    /** Selects [value] as the installed game engine; the app rebuilds its Weft runtime. */
    public fun selectGameEngine(value: DemoGameEngine) {
        gameEngine = value
    }

    /** Selects the provider the map page is configuring. Installing it is a separate step. */
    public fun selectMapProvider(value: DemoMapProvider) {
        mapProviderChoice = value
    }

    /** Records the key the user typed for [mapProviderChoice]. */
    public fun updateEnteredMapKey(value: String) {
        typedMapKeys[mapProviderChoice.id] = value
    }

    /** Installs the typed key as [mapProviderChoice]; the app rebuilds its Weft runtime. */
    public fun installMapProvider() {
        val key = enteredMapKey.trim()
        if (key.isEmpty()) return
        mapError = null
        activeMapKey = key
        mapProvider = mapProviderChoice
    }

    /** Removes the installed map provider and forgets the key it used. */
    public fun removeMapProvider() {
        mapError = null
        mapProvider?.let { typedMapKeys.remove(it.id) }
        mapProvider = null
        activeMapKey = ""
    }

    /** Records a provider error so the map page can show it. */
    public fun reportMapError(throwable: Throwable) {
        mapError = throwable.message ?: throwable::class.simpleName ?: "Map error"
    }
}
