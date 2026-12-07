@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.ads

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

private var adSlotCounter: Int = 0

internal fun nextAdSlotId(): Int {
    adSlotCounter += 1
    return adSlotCounter
}

/**
 * Browser DOM interop for the Web ad slot.
 *
 * Every helper forwards to one JS expression so Kotlin/Wasm embeds the call without pulling the
 * browser DOM into `commonMain`. The container the module creates is marked `data-weft-owned` and
 * removed with the composition.
 */
internal fun ensureAdSenseRuntime(clientId: String): Unit = js(
    """{
        if (window.__weftAdSenseRuntime === clientId) return;
        window.__weftAdSenseRuntime = clientId;
        if (document.querySelector('script[data-weft-adsense]')) return;
        var script = document.createElement('script');
        script.async = true;
        script.crossOrigin = 'anonymous';
        script.setAttribute('data-weft-adsense', 'true');
        script.src = 'https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client='
            + encodeURIComponent(clientId);
        script.onerror = function () { window.__weftAdSenseError = 'AdSense script failed to load'; };
        (document.head || document.documentElement).appendChild(script);
    }""",
)

internal fun createAdContainer(id: String): Unit = js(
    """{
        if (document.getElementById(id)) return;
        var container = document.createElement('div');
        container.id = id;
        container.setAttribute('data-weft-owned', 'true');
        container.style.position = 'fixed';
        container.style.border = '0';
        container.style.overflow = 'hidden';
        container.style.background = 'transparent';
        container.style.zIndex = '1';
        document.body.appendChild(container);
    }""",
)

internal fun placeAdContainer(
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

/**
 * Mounts the slot markup and, for an AdSense unit, asks the AdSense runtime to fill it.
 *
 * An asynchronous fill reports its own failure, so the caller reads [readAdSenseError] after the
 * runtime had a chance to run and keeps the slot in its loading state until then.
 */
internal fun mountAdSlot(id: String, markup: String, isAdSenseUnit: Boolean): Unit = js(
    """{
        var container = document.getElementById(id);
        if (!container) return;
        container.innerHTML = markup;
        if (!isAdSenseUnit) {
            window.__weftAdSenseError = '';
            return;
        }
        window.__weftAdSenseError = '';
        var ins = container.querySelector('ins.adsbygoogle');
        if (!ins) {
            window.__weftAdSenseError = 'AdSense slot markup is missing the ins element';
            return;
        }
        try {
            (window.adsbygoogle = window.adsbygoogle || []).push({});
        } catch (error) {
            window.__weftAdSenseError = String(error);
        }
    }""",
)

internal fun readAdSenseError(): String = js("window.__weftAdSenseError || ''")

/** The `data-ad-status` AdSense writes on the `ins` element: `filled`, `unfilled`, or empty. */
internal fun readAdSlotStatus(id: String): String = js(
    """{
        var container = document.getElementById(id);
        var ins = container && container.querySelector('ins.adsbygoogle');
        return ins ? (ins.getAttribute('data-ad-status') || '') : '';
    }""",
)

internal fun destroyAdContainer(id: String): Unit = js(
    """{
        var container = document.getElementById(id);
        if (container && container.parentNode) container.parentNode.removeChild(container);
    }""",
)
