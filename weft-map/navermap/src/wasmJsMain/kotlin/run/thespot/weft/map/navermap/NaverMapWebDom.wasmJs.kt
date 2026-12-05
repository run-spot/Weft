@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.map.navermap

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

private var naverMapSurfaceCounter: Int = 0

internal fun nextNaverMapSurfaceId(): Int {
    naverMapSurfaceCounter += 1
    return naverMapSurfaceCounter
}

/**
 * Browser DOM interop helpers for mounting and driving `window.__weftNaverMap`.
 *
 * Each helper forwards directly to a single JS expression so Kotlin/Wasm embeds the call without
 * pulling browser DOM bindings into `commonMain`.
 */
internal fun injectNaverMapRuntime(source: String): Unit = js(
    """{
        if (window.__weftNaverMapSource) return;
        window.__weftNaverMapSource = true;
        var script = document.createElement('script');
        script.textContent = source;
        (document.head || document.documentElement).appendChild(script);
    }""",
)

internal fun createNaverMapContainer(id: String): Unit = js(
    """{
        if (document.getElementById(id)) return;
        var container = document.createElement('div');
        container.id = id;
        container.setAttribute('data-weft-owned', 'true');
        container.style.position = 'fixed';
        container.style.border = '0';
        container.style.overflow = 'hidden';
        container.style.background = '#F3F4F6';
        container.style.zIndex = '1';
        document.body.appendChild(container);
    }""",
)

internal fun placeNaverMapContainer(
    id: String,
    left: Double,
    top: Double,
    width: Double,
    height: Double,
): Unit = js(
    """{
        var container = document.getElementById(id);
        if (!container) return;
        container.style.left = left + 'px';
        container.style.top = top + 'px';
        container.style.width = width + 'px';
        container.style.height = height + 'px';
    }""",
)

internal fun createNaverMap(id: String, key: String): Unit = js(
    """{
        if (window.__weftNaverMap) window.__weftNaverMap.create(id, key, id);
    }""",
)

internal fun applyNaverMap(id: String, payload: String): Unit = js(
    """{
        if (window.__weftNaverMap) window.__weftNaverMap.apply(id, payload);
    }""",
)

internal fun popNaverMapEvents(): String = js(
    "window.__weftNaverMap ? window.__weftNaverMap.popEvents() : ''",
)

internal fun destroyNaverMap(id: String): Unit = js(
    """{
        if (window.__weftNaverMap) window.__weftNaverMap.destroy(id);
    }""",
)
