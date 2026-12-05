@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.map.kakaomap

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

private var kakaoMapSurfaceCounter: Int = 0

internal fun nextKakaoMapSurfaceId(): Int {
    kakaoMapSurfaceCounter += 1
    return kakaoMapSurfaceCounter
}

/**
 * Browser DOM interop helpers for mounting and driving `window.__weftKakaoMap`.
 *
 * Each helper forwards directly to a single JS expression so Kotlin/Wasm embeds the call without
 * pulling browser DOM bindings into `commonMain`.
 */
internal fun injectKakaoMapRuntime(source: String): Unit = js(
    """{
        if (window.__weftKakaoMapSource) return;
        window.__weftKakaoMapSource = true;
        var script = document.createElement('script');
        script.textContent = source;
        (document.head || document.documentElement).appendChild(script);
    }""",
)

internal fun createKakaoMapContainer(id: String): Unit = js(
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

internal fun placeKakaoMapContainer(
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

internal fun createKakaoMap(id: String, key: String): Unit = js(
    """{
        if (window.__weftKakaoMap) window.__weftKakaoMap.create(id, key, id);
    }""",
)

internal fun applyKakaoMap(id: String, payload: String): Unit = js(
    """{
        if (window.__weftKakaoMap) window.__weftKakaoMap.apply(id, payload);
    }""",
)

internal fun popKakaoMapEvents(): String = js(
    "window.__weftKakaoMap ? window.__weftKakaoMap.popEvents() : ''",
)

internal fun destroyKakaoMap(id: String): Unit = js(
    """{
        if (window.__weftKakaoMap) window.__weftKakaoMap.destroy(id);
    }""",
)
