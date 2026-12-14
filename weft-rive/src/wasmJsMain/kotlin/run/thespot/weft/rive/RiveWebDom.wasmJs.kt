@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.rive

import kotlin.io.encoding.Base64
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

private var riveCanvasCounter: Int = 0

/** Unique canvas id per surface, so two screens never drive one Rive instance. */
internal fun nextRiveCanvasId(): Int {
    riveCanvasCounter += 1
    return riveCanvasCounter
}

/**
 * Browser DOM interop for the Rive surface.
 *
 * Compose for Web paints the whole app onto one canvas, so a Rive artboard cannot be drawn "inside"
 * a composable: the surface gets its own fixed-position `<canvas>` over the layout bounds and
 * `@rive-app/canvas` renders into it. Every helper here is one JavaScript expression or block and
 * takes and returns only primitives, the shape `UnityWebDom` already proved: the Kotlin/Wasm glue
 * embeds the snippet inside an arrow function, so the enclosing function's parameters are the only
 * values it can see.
 *
 * The runtime itself is a UMD build loaded with a `<script>` element ([beginRiveScriptLoad]) rather
 * than a bundled `npm` import. A library that a browser app links cannot assume its own `npm`
 * dependency reached the app's install, and a `js("import …")` or `@JsModule` reference that cannot
 * be resolved fails the *bundle* of every app that links this module. A script element keeps the
 * failure at runtime, where the surface reports [WeftRiveState.Unsupported] and the rest of the app
 * keeps working. The URL is [WeftRiveWebRuntime.scriptUrl], so a host can serve the pinned build
 * itself, and `rive.wasm` is resolved next to it.
 *
 * The private `window.__weftRiveWeb` registry holds the loaded library and one record per surface
 * (`instance` plus an `events` array). Building that registry in JavaScript is what lets the Kotlin
 * side stay free of external types: values and events travel as strings and numbers.
 */

/** Where the browser surface loads `@rive-app/canvas` from, and where it looks for `rive.wasm`. */
public object WeftRiveWebRuntime {
    /**
     * The UMD build of `@rive-app/canvas` the surface loads, pinned to the version this module was
     * written against.
     *
     * A host that serves the runtime itself (from its own origin, behind its own CSP) assigns its own
     * URL before the first [WeftRive] composes. `rive.wasm` is fetched from the same directory, so a
     * self-hosted build needs `rive.js` and `rive.wasm` side by side.
     */
    public var scriptUrl: String = "https://unpkg.com/@rive-app/canvas@2.59.0/rive.js"
}

/** A `.riv` file's bytes as base64, the one string form this interop can carry. */
internal fun ByteArray.toRiveWebBase64(): String = Base64.encode(this)

/**
 * Loads the runtime script once per page.
 *
 * A second call while the script is loading or already loaded is a no-op, and a failed load leaves
 * `error` set so the surface can report it and a later surface can retry.
 */
internal fun beginRiveScriptLoad(url: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb || (window.__weftRiveWeb = { lib: null, loading: false, error: null, surfaces: {} });
        if (registry.lib || registry.loading) return;
        registry.error = null;
        registry.loading = true;
        var script = document.createElement('script');
        script.src = url;
        script.async = true;
        script.onload = function () {
            registry.loading = false;
            if (!window.rive) {
                registry.error = 'The Rive runtime script loaded without exposing window.rive.';
                return;
            }
            registry.lib = window.rive;
            try {
                if (registry.lib.RuntimeLoader) {
                    registry.lib.RuntimeLoader.setWasmUrl(new URL('rive.wasm', url).href);
                    registry.lib.RuntimeLoader.setWasmFallbackUrl(null);
                }
            } catch (failure) {
                registry.error = String(failure);
            }
        };
        script.onerror = function () {
            registry.loading = false;
            registry.error = 'The Rive runtime script could not be loaded from ' + url + '.';
        };
        document.head.appendChild(script);
    }""",
)

/** `''` while the script is loading, `'ready'` once it can be used, `'error:<reason>'` when it failed. */
internal fun riveScriptStatus(): String = js(
    """(function () {
        var registry = window.__weftRiveWeb;
        if (!registry) return '';
        if (registry.lib) return 'ready';
        if (registry.error) return 'error:' + registry.error;
        return '';
    })()""",
)

/**
 * Creates the canvas and the Rive instance that draws into it.
 *
 * The instance is created once per surface: a second call for the same id is a no-op, because the
 * caller already owns the file that instance loaded.
 */
internal fun createRiveSurface(
    id: String,
    base64: String,
    artboard: String?,
    stateMachine: String?,
    autoplay: Boolean,
    fit: String,
    alignment: String,
    interactive: Boolean,
): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        if (!registry || !registry.lib) return;
        var surface = registry.surfaces[id] || (registry.surfaces[id] = { instance: null, events: [] });
        if (surface.instance) return;
        var canvas = document.getElementById(id);
        if (!canvas) return;
        var bytes = Uint8Array.from(atob(base64), function (character) { return character.charCodeAt(0); });
        var params = {
            canvas: canvas,
            buffer: bytes.buffer,
            autoplay: autoplay,
            enableRiveAssetCDN: false,
            shouldDisableRiveListeners: !interactive,
            artboard: artboard ? artboard : undefined,
            stateMachine: stateMachine ? stateMachine : undefined
        };
        surface.events.length = 0;
        var instance = new registry.lib.Rive(params);
        instance.on('load', function () { surface.events.push('load'); });
        instance.on('loaderror', function (event) {
            var detail = 'The Rive file could not be loaded.';
            if (event && event.data) detail = String(event.data);
            surface.events.push('error:' + detail);
        });
        try {
            instance.layout = instance.layout.copyWith({ fit: fit, alignment: alignment });
        } catch (failure) {
            surface.events.push('error:' + String(failure));
        }
        surface.instance = instance;
    }""",
)

/** Creates the fixed-position canvas the surface draws into, above the Compose canvas. */
internal fun createRiveCanvas(id: String, interactive: Boolean): Unit = js(
    """{
        if (document.getElementById(id)) return;
        var canvas = document.createElement('canvas');
        canvas.id = id;
        canvas.setAttribute('data-weft-owned', 'true');
        canvas.style.position = 'fixed';
        canvas.style.display = 'block';
        canvas.style.border = '0';
        canvas.style.margin = '0';
        canvas.style.padding = '0';
        canvas.style.background = 'transparent';
        canvas.style.zIndex = '1';
        canvas.style.pointerEvents = interactive ? 'auto' : 'none';
        document.body.appendChild(canvas);
    }""",
)

/** Moves and sizes the canvas to the surface's CSS-pixel bounds. */
internal fun placeRiveCanvas(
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

/**
 * Matches the drawing buffer to the canvas's CSS size and the device pixel ratio.
 *
 * The runtime reads the element's box itself and assigns `width`/`height`, so the caller must not
 * write them: this call is the only place the ratio is applied, which is why a resize, a zoom, and a
 * move to a different-density screen all end here.
 */
internal fun resizeRiveSurface(id: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        if (!surface || !surface.instance) return;
        surface.instance.resizeDrawingSurfaceToCanvas(window.devicePixelRatio || 1);
    }""",
)

/** Applies a new fit and alignment to a live surface. */
internal fun setRiveLayout(id: String, fit: String, alignment: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        if (!surface || !surface.instance) return;
        surface.instance.layout = surface.instance.layout.copyWith({ fit: fit, alignment: alignment });
    }""",
)

/** Pauses or resumes the state machine. */
internal fun setRivePaused(id: String, paused: Boolean): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        if (!surface || !surface.instance) return;
        if (paused) surface.instance.pause(); else surface.instance.play();
    }""",
)

/** Restarts the state machine from its authored entry state. */
internal fun resetRiveSurface(id: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        if (!surface || !surface.instance) return;
        surface.instance.reset({ autoplay: true });
    }""",
)

/** Writes a number data-binding property. */
internal fun setRiveNumber(id: String, path: String, value: Double): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        var instance = surface && surface.instance && surface.instance.viewModelInstance;
        if (!instance) return;
        var property = instance.number(path);
        if (property) property.value = value;
    }""",
)

/** Writes a boolean data-binding property. */
internal fun setRiveBoolean(id: String, path: String, value: Boolean): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        var instance = surface && surface.instance && surface.instance.viewModelInstance;
        if (!instance) return;
        var property = instance.boolean(path);
        if (property) property.value = value;
    }""",
)

/** Writes a string data-binding property. */
internal fun setRiveString(id: String, path: String, value: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        var instance = surface && surface.instance && surface.instance.viewModelInstance;
        if (!instance) return;
        var property = instance.string(path);
        if (property) property.value = value;
    }""",
)

/** Writes an enum data-binding property by its authored value name. */
internal fun setRiveEnum(id: String, path: String, value: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        var instance = surface && surface.instance && surface.instance.viewModelInstance;
        if (!instance) return;
        var property = instance.enum(path);
        if (property) property.value = value;
    }""",
)

/** Fires a trigger data-binding property once. */
internal fun fireRiveTrigger(id: String, path: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        var instance = surface && surface.instance && surface.instance.viewModelInstance;
        if (!instance) return;
        var property = instance.trigger(path);
        if (property) property.trigger();
    }""",
)

/**
 * Reports one number property's values into the surface's event queue.
 *
 * Values travel through the same drained queue as load and error events (`n:<path>=<value>`), so the
 * Kotlin side needs no callback into JavaScript and no external type. The first value is reported at
 * subscription, which is what a screen expects from a state flow.
 */
internal fun observeRiveNumber(id: String, path: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        var instance = surface && surface.instance && surface.instance.viewModelInstance;
        if (!instance) return;
        surface.observed = surface.observed || {};
        if (surface.observed[path]) return;
        var property = instance.number(path);
        if (!property) return;
        var report = function () { surface.events.push('n:' + path + '=' + property.value); };
        surface.observed[path] = { property: property, report: report };
        property.on(report);
        report();
    }""",
)

/** Drains the surface's queued events; items are separated by a newline. */
internal fun popRiveEvents(id: String): String = js(
    """(function () {
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        if (!surface || surface.events.length === 0) return '';
        var drained = surface.events.join('\n');
        surface.events.length = 0;
        return drained;
    })()""",
)

/** Releases the instance, its canvas, and its observers. Safe to call twice. */
internal fun disposeRiveSurface(id: String): Unit = js(
    """{
        var registry = window.__weftRiveWeb;
        var surface = registry && registry.surfaces[id];
        if (surface) {
            if (surface.instance) {
                try { surface.instance.cleanup(); } catch (failure) { }
            }
            delete registry.surfaces[id];
        }
        var canvas = document.getElementById(id);
        if (canvas && canvas.parentNode) canvas.parentNode.removeChild(canvas);
    }""",
)
