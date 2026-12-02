package run.thespot.weft.demo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.koin.core.annotation.Single

@Single
public class DemoSession {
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
