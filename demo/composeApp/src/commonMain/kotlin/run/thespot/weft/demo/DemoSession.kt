package run.thespot.weft.demo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.koin.core.annotation.Single
import run.thespot.weft.core.designsystem.WeftSnackbarState

@Single
public class DemoSession {
    /** App-level feedback bar, hosted by the demo scaffold. */
    public val snackbar: WeftSnackbarState = WeftSnackbarState()

    public var enteredNativeAppKey: String by mutableStateOf("")
        private set

    public var activeNativeAppKey: String by mutableStateOf("")
        private set

    public var mapError: String? by mutableStateOf(null)
        private set

    public fun updateEnteredNativeAppKey(value: String): Unit {
        enteredNativeAppKey = value
    }

    public fun installMapProvider(): Unit {
        val key = enteredNativeAppKey.trim()
        if (key.isNotEmpty()) {
            mapError = null
            activeNativeAppKey = key
        }
    }

    public fun removeMapProvider(): Unit {
        mapError = null
        activeNativeAppKey = ""
        enteredNativeAppKey = ""
    }

    public fun reportMapError(throwable: Throwable): Unit {
        mapError = throwable.message ?: throwable::class.simpleName ?: "Map error"
    }
}
