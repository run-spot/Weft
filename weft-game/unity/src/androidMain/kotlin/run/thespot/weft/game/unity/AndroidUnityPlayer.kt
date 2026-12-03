package run.thespot.weft.game.unity

import android.app.Activity
import android.content.Context
import android.view.View
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import run.thespot.weft.core.game.WeftGameBridge
import run.thespot.weft.core.game.WeftGameMessage

/**
 * `UnityPlayer` adapter that never links the Unity runtime.
 *
 * A Unity Android export ships `unityLibrary`, an AAR that carries the Unity player and its native
 * libraries. That AAR is produced per project and cannot be published as part of a Weft artifact, so
 * this adapter reaches the player reflectively; the app that exports the game supplies it and this
 * module only drives it.
 *
 * Unity moved its player between versions, so the adapter resolves a small candidate set instead of
 * one exact signature:
 *
 * - Player class: `UnityPlayerForActivityOrService` (Unity 2023.1 and Unity 6, where `UnityPlayer`
 *   itself is abstract), then `UnityPlayer` (Unity 2022 LTS and older).
 * - Constructor: `(Activity)`, then `(Context)`.
 * - View: the player instance when it is a `View`, otherwise `getFrameLayout()`/`getView()`.
 * - Lifecycle: `onResume()`/`onPause()` (Unity 6), then `resume()`/`pause()` (older).
 *
 * Every lookup failure names the step and the export that fixes it; nothing here guesses silently.
 *
 * @param activity activity that owns the player. Unity needs a live activity context, not an
 *   application context or a wrapper around one.
 */
internal class AndroidUnityPlayer(
    private val activity: Activity,
) : WeftGameBridge {
    private val playerClass: Class<*> = loadPlayerClass()
    private val player: Any = createPlayer()
    private var disposed: Boolean = false

    /** The view to place in the Compose surface. */
    fun createPlayerView(): View {
        (player as? View)?.let { return it }
        for (methodName in VIEW_METHODS) {
            val method = methodOrNull(playerClass, methodName) ?: continue
            val candidate = try {
                method.invoke(player)
            } catch (failure: ReflectiveOperationException) {
                throw UnityGameException(
                    "${playerClass.name}.$methodName() failed while resolving the Unity view.",
                    failure,
                )
            }
            (candidate as? View)?.let { return it }
        }
        throw UnityGameException(
            "The Unity player from ${playerClass.name} exposed no View. A Unity 6 export returns it " +
                "through getFrameLayout(); re-export unityLibrary from the Unity version the app uses.",
        )
    }

    override fun send(message: WeftGameMessage) {
        val method = sendMessageMethod()
        try {
            method.invoke(null, message.target, message.method, message.payload)
        } catch (failure: ReflectiveOperationException) {
            throw UnityGameException(
                "UnitySendMessage could not deliver '${message.method}' to '${message.target}'.",
                failure,
            )
        }
    }

    override fun pause() {
        callFirstAvailable(PAUSE_METHODS)
        setWindowFocus(false)
    }

    override fun resume() {
        callFirstAvailable(RESUME_METHODS)
        setWindowFocus(true)
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        callFirstAvailable(DESTROY_METHODS)
    }

    private fun createPlayer(): Any {
        for (parameterType in CONSTRUCTOR_PARAMETERS) {
            val constructor = try {
                playerClass.getConstructor(parameterType.java)
            } catch (_: NoSuchMethodException) {
                continue
            }
            return try {
                constructor.newInstance(activity)
            } catch (failure: ReflectiveOperationException) {
                throw UnityGameException(
                    "$playerClass could not be created. Unity may be missing native libraries for " +
                        "this device ABI; a modern export ships arm64-v8a.",
                    failure,
                )
            }
        }
        throw UnityGameException(
            "$playerClass has neither an (Activity) nor a (Context) constructor. The exported " +
                "unityLibrary AAR is not a Unity player this adapter can drive.",
        )
    }

    /**
     * Calls the first lifecycle method this Unity version exposes.
     *
     * Lifecycle control is best effort on purpose: a player without `onResume()`/`pause()` keeps
     * running instead of failing the surface, because a missing pause must not stop a game the user
     * is playing. Message delivery stays strict, because that breaks app logic.
     */
    private fun callFirstAvailable(methodNames: List<String>) {
        for (methodName in methodNames) {
            val method = methodOrNull(playerClass, methodName) ?: continue
            try {
                method.invoke(player)
            } catch (failure: ReflectiveOperationException) {
                throw UnityGameException("${playerClass.name}.$methodName() failed.", failure)
            }
            return
        }
    }

    private fun setWindowFocus(focused: Boolean) {
        val method = try {
            playerClass.getMethod("windowFocusChanged", Boolean::class.javaPrimitiveType)
        } catch (_: NoSuchMethodException) {
            return
        }
        try {
            method.invoke(player, focused)
        } catch (failure: ReflectiveOperationException) {
            throw UnityGameException("${playerClass.name}.windowFocusChanged($focused) failed.", failure)
        }
    }

    private fun sendMessageMethod(): Method {
        for (candidateClass in sendMessageClasses()) {
            methodOrNull(
                candidateClass,
                SEND_MESSAGE_METHOD,
                String::class.java,
                String::class.java,
                String::class.java,
            )?.let { return it }
        }
        throw UnityGameException(
            "No UnitySendMessage(target, method, payload) was found. Export Unity as a library " +
                "(Unity as a Library) into the Android build so unityLibrary is on the app classpath.",
        )
    }

    private fun sendMessageClasses(): List<Class<*>> {
        val playerClassRef = playerClass
        val legacyClass = runCatching { Class.forName(LEGACY_PLAYER_CLASS_NAME) }.getOrNull()
        return listOfNotNull(playerClassRef, legacyClass).distinct()
    }

    private fun methodOrNull(type: Class<*>, name: String, vararg parameters: Class<*>): Method? =
        try {
            type.getMethod(name, *parameters)
        } catch (_: NoSuchMethodException) {
            null
        }

    private fun loadPlayerClass(): Class<*> {
        for (className in PLAYER_CLASSES) {
            val candidate = runCatching { Class.forName(className) }.getOrNull() ?: continue
            if (Modifier.isAbstract(candidate.modifiers)) continue
            return candidate
        }
        throw UnityGameException(
            "No Unity player class is on the app classpath. Export the Unity project as an Android " +
                "library and add its unityLibrary module to the app that installs UnityGame.",
        )
    }

    private companion object {
        const val LEGACY_PLAYER_CLASS_NAME = "com.unity3d.player.UnityPlayer"
        const val SEND_MESSAGE_METHOD = "UnitySendMessage"

        val PLAYER_CLASSES = listOf(
            "com.unity3d.player.UnityPlayerForActivityOrService",
            LEGACY_PLAYER_CLASS_NAME,
        )
        val CONSTRUCTOR_PARAMETERS = listOf(Activity::class, Context::class)
        val VIEW_METHODS = listOf("getFrameLayout", "getView", "getPlayerView")
        val PAUSE_METHODS = listOf("onPause", "pause")
        val RESUME_METHODS = listOf("onResume", "resume")
        val DESTROY_METHODS = listOf("destroy", "quit")
    }
}
