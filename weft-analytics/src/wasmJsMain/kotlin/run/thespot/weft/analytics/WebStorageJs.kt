@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.analytics

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/** Reads [key] from `localStorage`, or an empty string when the page has none. */
internal fun webStorageGet(key: String): String =
    js("(globalThis.localStorage ? (globalThis.localStorage.getItem(key) || '') : '')")

/** Writes [value] to `localStorage`. */
internal fun webStorageSet(key: String, value: String): Unit =
    js("{ if (globalThis.localStorage) globalThis.localStorage.setItem(key, value); }")

/** Removes [key] from `localStorage`. */
internal fun webStorageRemove(key: String): Unit =
    js("{ if (globalThis.localStorage) globalThis.localStorage.removeItem(key); }")
