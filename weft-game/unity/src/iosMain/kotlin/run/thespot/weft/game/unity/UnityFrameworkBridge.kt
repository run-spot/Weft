package run.thespot.weft.game.unity

import platform.UIKit.UIView

/**
 * The app-supplied bridge to an iOS `UnityFramework`.
 *
 * A Unity iOS export produces `UnityFramework.framework`, a per-project binary that must be linked
 * into the app itself, so a published Weft artifact cannot import or link it. The app therefore
 * declares one small Swift type that conforms to this interface and forwards to
 * `UnityFramework.getInstance()`; this module owns the surface, the lifecycle, and the message
 * routing around it.
 *
 * ```swift
 * final class AppUnityBridge: NSObject, UnityFrameworkBridge {
 *     private var framework: UnityFramework?
 *
 *     func load(listener: UnityFrameworkListener) -> UIView {
 *         let framework = UnityFramework.getInstance()
 *         framework.setDataBundleId("com.unity3d.framework")
 *         framework.runEmbedded()
 *         self.framework = framework
 *         return framework.appController()!.rootView
 *     }
 *
 *     func send(target: String, method: String, payload: String) {
 *         framework?.sendMessageToGO(withName: target, functionName: method, message: payload)
 *     }
 *
 *     func pause() { framework?.pause(true) }
 *     func resume() { framework?.pause(false) }
 *     func dispose() { framework?.unloadApplication() }
 * }
 *
 * UnityFrameworkBridgeRegistry.shared.install(bridge: AppUnityBridge())
 * ```
 *
 * Unity calls back into the app through a `[DllImport("__Internal")]` function; that function
 * forwards to the [UnityFrameworkListener] instance it was handed in [load].
 */
public interface UnityFrameworkBridge {
    /**
     * Loads the framework and returns the view that hosts Unity.
     *
     * Called once per game surface, on the main thread. The returned view is placed inside the
     * Compose surface and resized to it.
     */
    public fun load(listener: UnityFrameworkListener): UIView

    /** Forwards one message to the game; the Unity equivalent of `UnitySendMessage`. */
    public fun send(target: String, method: String, payload: String)

    /** Pauses the Unity player. */
    public fun pause()

    /** Resumes the Unity player. */
    public fun resume()

    /** Unloads Unity and releases its view, audio, and graphics resources. */
    public fun dispose()
}

/**
 * Callbacks the host hands to [UnityFrameworkBridge.load].
 *
 * The bridge forwards the engine's reports here instead of touching the controller, so a game that
 * reports from a non-main Unity thread still reaches a single serialized state.
 */
public interface UnityFrameworkListener {
    /** The first scene finished loading; the game loop is running. */
    public fun onReady()

    /** Scene loading progress between `0f` and `1f`. */
    public fun onLoading(progress: Float)

    /** One game-to-app message; see `WeftGameController.messages`. */
    public fun onMessage(target: String, method: String, payload: String)

    /** A failure the HUD should show. */
    public fun onError(message: String)
}

/**
 * Process-wide registry for the app's Unity bridge.
 *
 * `UnityFramework` is a process singleton, so the bridge that talks to it is registered once at app
 * start rather than per screen:
 *
 * ```swift
 * UnityFrameworkBridgeRegistry.shared.install(bridge: AppUnityBridge())
 * ```
 *
 * A surface composed before the bridge is registered reports
 * [run.thespot.weft.core.game.WeftGameState.Unsupported] with an explanation instead of rendering an
 * empty box.
 */
public object UnityFrameworkBridgeRegistry {
    private var installed: UnityFrameworkBridge? = null

    /** Registers [bridge] for every game surface in this process. */
    public fun install(bridge: UnityFrameworkBridge) {
        installed = bridge
    }

    /** Forgets the registered bridge, for example when the app tears Unity down. */
    public fun clear() {
        installed = null
    }

    internal fun current(): UnityFrameworkBridge? = installed
}
