@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.login

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/**
 * Browser `window.localStorage`-backed [LoginStorage] for Kotlin/Wasm applications.
 *
 * Each entry is stored under a key prefixed with the SHA-256 hash of [namespace] so multiple
 * Supabase projects sharing one browser origin do not collide. Browser storage is not encrypted;
 * cross-site scripting (XSS) is the effective security boundary, and production web applications
 * must never log stored token values.
 */
public class WasmLoginStorage(
    namespace: String = "default",
) : StatefulLoginStorage {
    private val keyPrefix: String = "weft-login:${base64Url(sha256(namespace.encodeToByteArray()))}:"

    /**
     * Probes `window.localStorage` by writing and removing a scratch entry.
     *
     * A browser without storage, in a private window whose quota is zero, or with storage disabled
     * throws on the write, which means the session could not be kept here. There is no locked state
     * in a browser: the answer is [LoginStorageAvailability.Available] or
     * [LoginStorageAvailability.Unsupported].
     */
    public override suspend fun availability(): LoginStorageAvailability = try {
        val probeKey = "${keyPrefix}__weft_login_probe"
        jsLocalStorageSet(probeKey, "1")
        jsLocalStorageRemove(probeKey)
        LoginStorageAvailability.Available
    } catch (_: Throwable) {
        LoginStorageAvailability.Unsupported
    }

    /** Returns the stored value for [key], or `null` when absent. */
    public override suspend fun get(key: String): String? = try {
        jsLocalStorageGet("$keyPrefix$key")
    } catch (_: Throwable) {
        throw IllegalStateException(STORAGE_UNAVAILABLE_MESSAGE)
    }

    /** Persists [value] under [key] in `window.localStorage`. */
    public override suspend fun put(key: String, value: String): Unit {
        try {
            jsLocalStorageSet("$keyPrefix$key", value)
        } catch (_: Throwable) {
            throw IllegalStateException(STORAGE_UNAVAILABLE_MESSAGE)
        }
    }

    /** Removes [key] from `window.localStorage`. */
    public override suspend fun remove(key: String): Unit {
        try {
            jsLocalStorageRemove("$keyPrefix$key")
        } catch (_: Throwable) {
            throw IllegalStateException(STORAGE_UNAVAILABLE_MESSAGE)
        }
    }

    private companion object {
        const val STORAGE_UNAVAILABLE_MESSAGE: String =
            "Browser localStorage is unavailable; WeftLogin needs it to keep the PKCE verifier and session."
    }
}

internal actual fun createLoginHttpClient(): HttpClient = HttpClient(Js)

internal actual fun secureRandomBytes(size: Int): ByteArray {
    require(size >= 0) { "Random byte count must not be negative." }
    if (size == 0) return ByteArray(0)
    val hex = try {
        jsSecureRandomHex(size)
    } catch (_: Throwable) {
        null
    } ?: throw IllegalStateException("Web Crypto getRandomValues is unavailable.")
    return decodeHex(hex, expectedByteCount = size)
}

internal actual fun platformEpochSeconds(): Long = jsEpochSeconds().toLong()

private fun jsLocalStorageGet(key: String): String? =
    js("window.localStorage.getItem(key)")

private fun jsLocalStorageSet(key: String, value: String): Unit =
    js("window.localStorage.setItem(key, value)")

private fun jsLocalStorageRemove(key: String): Unit =
    js("window.localStorage.removeItem(key)")

private fun jsSecureRandomHex(size: Int): String? = js(
    """
    (() => {
        const cryptoObj = globalThis.crypto;
        if (!cryptoObj || typeof cryptoObj.getRandomValues !== 'function') {
            return null;
        }
        const bytes = new Uint8Array(size);
        cryptoObj.getRandomValues(bytes);
        let hex = '';
        for (let i = 0; i < bytes.length; i++) {
            hex += bytes[i].toString(16).padStart(2, '0');
        }
        return hex;
    })()
    """,
)

private fun jsEpochSeconds(): Double =
    js("Math.floor(Date.now() / 1000)")

private fun decodeHex(hex: String, expectedByteCount: Int): ByteArray {
    check(hex.length == expectedByteCount * 2) {
        "Web Crypto returned an unexpected random byte length."
    }
    val bytes = ByteArray(expectedByteCount)
    for (index in 0 until expectedByteCount) {
        val high = hexNibble(hex[index * 2])
        val low = hexNibble(hex[index * 2 + 1])
        bytes[index] = ((high shl 4) or low).toByte()
    }
    return bytes
}

private fun hexNibble(character: Char): Int = when (character) {
    in '0'..'9' -> character - '0'
    in 'a'..'f' -> character - 'a' + 10
    in 'A'..'F' -> character - 'A' + 10
    else -> throw IllegalStateException("Web Crypto returned non-hexadecimal output.")
}
