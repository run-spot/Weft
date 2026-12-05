package run.thespot.weft.demo.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.koin.core.annotation.Single
import run.thespot.weft.core.designsystem.WeftSnackbarState

/**
 * App-level state shared by the catalog and every capability demo.
 *
 * The state lives above the navigation host so a demo screen can change something the app frame
 * owns - the installed design system, the Kakao map provider, or the snackbar the scaffold hosts -
 * without reaching into another feature module.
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

    /** Key the user is typing into the map page. */
    public var enteredNativeAppKey: String by mutableStateOf("")
        private set

    /** Key the app runtime installed the Kakao map provider with, or blank when none is installed. */
    public var activeNativeAppKey: String by mutableStateOf("")
        private set

    /** Last map error reported by the provider. */
    public var mapError: String? by mutableStateOf(null)
        private set

    /** Selects [value] as the installed design system; the app rebuilds its Weft runtime. */
    public fun selectDesignSystem(value: DemoDesignSystem) {
        designSystem = value
    }

    /** Selects [value] as the installed game engine; the app rebuilds its Weft runtime. */
    public fun selectGameEngine(value: DemoGameEngine) {
        gameEngine = value
    }

    /** Records the key the user typed. */
    public fun updateEnteredNativeAppKey(value: String) {
        enteredNativeAppKey = value
    }

    /** Installs the typed key as the Kakao map provider; the app rebuilds its Weft runtime. */
    public fun installMapProvider() {
        val key = enteredNativeAppKey.trim()
        if (key.isEmpty()) return
        mapError = null
        activeNativeAppKey = key
    }

    /** Removes the installed Kakao map provider and forgets the key. */
    public fun removeMapProvider() {
        mapError = null
        activeNativeAppKey = ""
        enteredNativeAppKey = ""
    }

    /** Records a provider error so the map page can show it. */
    public fun reportMapError(throwable: Throwable) {
        mapError = throwable.message ?: throwable::class.simpleName ?: "Map error"
    }
}
