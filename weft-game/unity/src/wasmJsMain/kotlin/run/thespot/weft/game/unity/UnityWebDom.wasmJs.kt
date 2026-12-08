@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.game.unity

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

private var unityCanvasCounter: Int = 0

/** Unique canvas id for one surface, so two screens never share one WebGL context. */
internal fun nextUnityCanvasId(): Int {
    unityCanvasCounter += 1
    return unityCanvasCounter
}

/**
 * Browser DOM interop for the Unity WebGL canvas.
 *
 * Each helper is a single JavaScript expression or block, so Kotlin/Wasm does not pull browser DOM
 * bindings into `commonMain` and the Web surface stays as thin as the Kakao map's. Everything that
 * decides behavior - the runtime source, the configuration JSON, the message scripts - lives in
 * `commonMain` and is unit tested there; this file only touches the document.
 */

/** Installs [source] as `window.__weftUnity`; the runtime itself ignores a second installation. */
internal fun injectUnityWebRuntime(source: String): Unit = js(
    """{
        if (window.__weftUnity) return;
        var script = document.createElement('script');
        script.textContent = source;
        (document.head || document.documentElement).appendChild(script);
    }""",
)

/**
 * Creates the canvas the build renders into.
 *
 * It is a fixed-position element above the Compose canvas, kept aligned with the surface's layout
 * bounds by [placeUnityWebCanvas]. A Compose HUD drawn after the game surface stays behind this
 * element on Web: the DOM canvas is a separate layer, so a HUD that must sit above the game belongs
 * in the Unity build on this target.
 */
internal fun createUnityWebCanvas(id: String): Unit = js(
    """{
        if (document.getElementById(id)) return;
        var canvas = document.createElement('canvas');
        canvas.id = id;
        canvas.setAttribute('data-weft-owned', 'true');
        canvas.style.position = 'fixed';
        canvas.style.border = '0';
        canvas.style.margin = '0';
        canvas.style.padding = '0';
        canvas.style.display = 'block';
        canvas.style.background = '#111827';
        canvas.style.zIndex = '1';
        document.body.appendChild(canvas);
    }""",
)

/** Moves and sizes the canvas to the surface's CSS-pixel bounds. */
internal fun placeUnityWebCanvas(
    id: String,
    left: Double,
    top: Double,
    width: Double,
    height: Double,
): Unit = js(
    """{
        var canvas = document.getElementById(id);
        if (!canvas) return;
        canvas.style.left = left + 'px';
        canvas.style.top = top + 'px';
        canvas.style.width = width + 'px';
        canvas.style.height = height + 'px';
    }""",
)

/** Starts the build on [canvasId] with [configJson] as its `createUnityInstance` configuration. */
internal fun bootUnityWeb(canvasId: String, configJson: String): Unit = js(
    """{
        if (window.__weftUnity) window.__weftUnity.boot(canvasId, configJson);
    }""",
)

/** Delivers one message; `false` means no instance accepted it. */
internal fun sendUnityWebMessage(target: String, method: String, payload: String): Boolean =
    js("window.__weftUnity ? window.__weftUnity.send(target, method, payload) : false")

/** Pauses the build, best effort; a WebGL build without a pause hook keeps running. */
internal fun pauseUnityWeb(): Unit = js("{ if (window.__weftUnity) window.__weftUnity.pause(); }")

/** Resumes the build, best effort. */
internal fun resumeUnityWeb(): Unit = js("{ if (window.__weftUnity) window.__weftUnity.resume(); }")

/** Drains the report queue; an empty string means nothing was reported since the last call. */
internal fun popUnityWebEvents(): String =
    js("window.__weftUnity ? window.__weftUnity.popEvents() : ''")

/**
 * Stops the build and removes the canvas, exactly once per surface.
 *
 * `quit()` is idempotent in the runtime, and removing a canvas that is already gone is a no-op, so
 * a surface released twice - by the composition and by a host teardown - cannot throw.
 */
internal fun disposeUnityWeb(id: String): Unit = js(
    """{
        if (window.__weftUnity) window.__weftUnity.quit();
        var canvas = document.getElementById(id);
        if (canvas && canvas.parentNode) canvas.parentNode.removeChild(canvas);
    }""",
)
