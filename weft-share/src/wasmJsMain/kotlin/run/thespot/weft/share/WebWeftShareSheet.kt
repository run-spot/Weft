@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalEncodingApi::class)

package run.thespot.weft.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/** The dispatcher a handler uses on the Web when the app does not supply a scope. */
internal actual fun weftDeepLinkDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

/**
 * The browser share surface.
 *
 * `navigator.share` has two conditions the module cannot work around, so the adapter is built around
 * them rather than pretending they are not there:
 *
 * - It must be called inside a user gesture (a "transient activation"). [WeftShareLauncher.share] is
 *   called from a click handler and calls into the page synchronously, so the gesture is still live.
 * - It returns a promise, and Kotlin/Wasm cannot await one. The page runtime keeps the outcome in a
 *   small object on `globalThis` and the adapter polls it, the same shape `weft-push` uses for the
 *   service worker.
 *
 * Files travel as base64 because a Kotlin `ByteArray` does not cross into JavaScript as a typed
 * array; the cap keeps that copy affordable. A browser without `navigator.share` falls back to
 * `navigator.clipboard` for text and links and reports [WeftShareResult.CopiedToClipboard].
 */
@Composable
internal actual fun rememberWeftPlatformShareSheet(
    session: WeftShareSession,
    onResult: (WeftShareResult) -> Unit,
): WeftShareLauncher {
    val scope = rememberCoroutineScope()
    val latestOnResult by rememberUpdatedState(onResult)
    return remember(session, scope) {
        installWebShareRuntime()
        WebWeftShareLauncher(session = session, scope = scope) { result -> latestOnResult(result) }
    }
}

/** Drives the page runtime and reports what it settles on. */
private class WebWeftShareLauncher(
    private val session: WeftShareSession,
    private val scope: CoroutineScope,
    private val onResult: (WeftShareResult) -> Unit,
) : WeftShareLauncher {
    override val capability: WeftShareCapability = webShareCapability()

    override val state: StateFlow<WeftShareState> get() = session.state

    override fun share(request: WeftShareRequest) {
        val token = session.begin()
        request.emptyContentFailure()?.let {
            session.finish(token, WeftShareResult.Failed(it), onResult)
            return
        }
        if (capability == WeftShareCapability.None) {
            session.finish(
                token,
                WeftShareResult.Unavailable(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.Unsupported,
                        message = "This browser exposes neither navigator.share nor navigator.clipboard.",
                    ),
                ),
                onResult,
            )
            return
        }
        if (request.content.totalSizeBytes() > WEB_SHARE_MAX_BYTES) {
            session.finish(
                token,
                WeftShareResult.Failed(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.FileTooLarge,
                        message = "the share carries ${request.content.totalSizeBytes()} bytes, " +
                            "more than the ${WEB_SHARE_MAX_BYTES} byte browser limit",
                    ),
                ),
                onResult,
            )
            return
        }
        webShareReset()
        val title = request.previewTitle ?: request.subject ?: ""
        val copiedField = when (val content = request.content) {
            is WeftShareContent.Text -> {
                if (capability == WeftShareCapability.Sheet) {
                    webShareText(content.text, title)
                    null
                } else {
                    webCopyText(content.text, CODE_TEXT)
                    WeftShareClipboardField.Text
                }
            }
            is WeftShareContent.Link -> {
                if (capability == WeftShareCapability.Sheet) {
                    webShareLink(content.url, content.text ?: request.subject ?: "", title)
                    null
                } else {
                    webCopyText(
                        content.text?.let { "${it}\n${content.url}" } ?: content.url,
                        CODE_LINK,
                    )
                    WeftShareClipboardField.Link
                }
            }
            is WeftShareContent.File -> {
                if (capability != WeftShareCapability.Sheet) {
                    session.finish(token, filesUnavailable(), onResult)
                    return
                }
                webShareAddFile(content.file.name, content.file.mimeType, encodeBase64(content.file.bytes))
                webShareFiles(title)
                null
            }
            is WeftShareContent.Files -> {
                if (capability != WeftShareCapability.Sheet) {
                    session.finish(token, filesUnavailable(), onResult)
                    return
                }
                for (file in content.files) {
                    webShareAddFile(file.name, file.mimeType, encodeBase64(file.bytes))
                }
                webShareFiles(title)
                null
            }
        }
        if (copiedField != null) {
            scope.launch {
                session.finish(
                    token,
                    WeftShareResult.CopiedToClipboard(setOf(copiedField)),
                    onResult,
                )
            }
            return
        }
        scope.launch {
            session.finish(token, awaitWebShareResult(), onResult)
        }
    }

    private suspend fun awaitWebShareResult(): WeftShareResult {
        var waited = 0L
        while (scope.isActive && waited < WEB_RESULT_TIMEOUT_MILLIS) {
            when (webShareStatus()) {
                STATUS_COMPLETED -> return WeftShareResult.Completed
                STATUS_CANCELLED -> return WeftShareResult.Cancelled
                STATUS_COPIED -> return WeftShareResult.CopiedToClipboard(
                    setOf(
                        if (webShareCode() == CODE_LINK) {
                            WeftShareClipboardField.Link
                        } else {
                            WeftShareClipboardField.Text
                        },
                    ),
                )
                STATUS_FAILED -> return WeftShareResult.Failed(
                    WeftShareFailure(
                        reason = when (webShareCode()) {
                            CODE_MIME_UNSUPPORTED -> WeftShareFailureReason.MimeUnsupported
                            CODE_NOT_ALLOWED -> WeftShareFailureReason.PermissionDenied
                            CODE_UNSUPPORTED -> WeftShareFailureReason.Unsupported
                            else -> WeftShareFailureReason.Platform
                        },
                        message = webShareMessage().ifBlank { "the browser share failed" },
                    ),
                )
            }
            delay(WEB_POLL_MILLIS)
            waited += WEB_POLL_MILLIS
        }
        return WeftShareResult.Failed(
            WeftShareFailure(
                reason = WeftShareFailureReason.Platform,
                message = "the browser did not report a share result",
            ),
        )
    }

    private fun filesUnavailable(): WeftShareResult = WeftShareResult.Unavailable(
        WeftShareFailure(
            reason = WeftShareFailureReason.Unsupported,
            message = "This browser has no navigator.share, so it cannot share files.",
        ),
    )

    private fun encodeBase64(bytes: ByteArray): String = Base64.encode(bytes)

    private companion object {
        const val WEB_SHARE_MAX_BYTES: Int = 8 * 1024 * 1024
        const val WEB_RESULT_TIMEOUT_MILLIS: Long = 120_000L
        const val WEB_POLL_MILLIS: Long = 50L
    }
}

private const val STATUS_COMPLETED = "completed"
private const val STATUS_CANCELLED = "cancelled"
private const val STATUS_COPIED = "copied"
private const val STATUS_FAILED = "failed"
private const val CODE_LINK = "link"
private const val CODE_TEXT = "text"
private const val CODE_MIME_UNSUPPORTED = "mime-unsupported"
private const val CODE_NOT_ALLOWED = "not-allowed"
private const val CODE_UNSUPPORTED = "unsupported"

/** Installs the page runtime once per document. */
internal fun installWebShareRuntime(): Unit = js(
    """{
        if (globalThis.__weftShare) return;
        var state = { status: 'idle', code: '', message: '' };
        var pendingFiles = [];
        function settle(status, code, message) {
            state.status = status;
            state.code = code || '';
            state.message = message || '';
        }
        function reason(error) {
            if (!error) return ['failed', 'platform', 'the share failed without an error'];
            if (error.name === 'AbortError') return ['cancelled', 'aborted', 'the user dismissed the sheet'];
            if (error.name === 'NotAllowedError') return ['failed', 'not-allowed', 'the browser requires a user gesture'];
            return ['failed', 'platform', String(error.message || error)];
        }
        function hasShare() {
            return typeof navigator !== 'undefined' && typeof navigator.share === 'function';
        }
        function hasClipboard() {
            return typeof navigator !== 'undefined' && !!navigator.clipboard &&
                typeof navigator.clipboard.writeText === 'function';
        }
        globalThis.__weftShare = {
            capability: function () {
                if (hasShare()) return 'sheet';
                if (hasClipboard()) return 'clipboard';
                return 'none';
            },
            status: function () { return state.status; },
            code: function () { return state.code; },
            message: function () { return state.message; },
            reset: function () {
                settle('idle', '', '');
                pendingFiles = [];
            },
            addFile: function (name, type, base64) {
                var binary = atob(base64 || '');
                var bytes = new Uint8Array(binary.length);
                for (var i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
                pendingFiles.push(new File([bytes], name, { type: type }));
            },
            shareText: function (text, title) {
                settle('pending', '', '');
                navigator.share({ text: text, title: title }).then(function () {
                    settle('completed', '', '');
                }, function (error) {
                    var outcome = reason(error);
                    settle(outcome[0], outcome[1], outcome[2]);
                });
            },
            shareLink: function (url, text, title) {
                settle('pending', '', '');
                var data = { url: url };
                if (text) data.text = text;
                if (title) data.title = title;
                navigator.share(data).then(function () {
                    settle('completed', '', '');
                }, function (error) {
                    var outcome = reason(error);
                    settle(outcome[0], outcome[1], outcome[2]);
                });
            },
            shareFiles: function (title) {
                if (!pendingFiles.length) {
                    settle('failed', 'mime-unsupported', 'no file was prepared for the sheet');
                    return;
                }
                if (typeof navigator.canShare !== 'function' || !navigator.canShare({ files: pendingFiles })) {
                    settle('failed', 'mime-unsupported', 'this browser cannot share these files');
                    return;
                }
                settle('pending', '', '');
                var data = { files: pendingFiles };
                if (title) data.title = title;
                navigator.share(data).then(function () {
                    settle('completed', '', '');
                    pendingFiles = [];
                }, function (error) {
                    var outcome = reason(error);
                    settle(outcome[0], outcome[1], outcome[2]);
                });
            },
            copyText: function (text, field) {
                settle('pending', '', '');
                navigator.clipboard.writeText(text).then(function () {
                    settle('copied', field, '');
                }, function (error) {
                    var outcome = reason(error);
                    settle(outcome[0], outcome[1], outcome[2]);
                });
            }
        };
    }""",
)

/** `sheet`, `clipboard`, or `none` for this browser. */
internal fun webShareCapability(): WeftShareCapability = when (webShareCapabilityCode()) {
    "sheet" -> WeftShareCapability.Sheet
    "clipboard" -> WeftShareCapability.ClipboardOnly
    else -> WeftShareCapability.None
}

/** The page runtime's capability tag; a `js` call must be a whole function body. */
internal fun webShareCapabilityCode(): String =
    js("globalThis.__weftShare ? globalThis.__weftShare.capability() : 'none'")

/** Clears the previous request's state and prepared files. */
internal fun webShareReset(): Unit = js("{ if (globalThis.__weftShare) globalThis.__weftShare.reset(); }")

/**
 * Shares [text] through the page.
 *
 * The call must happen synchronously inside the click handler: the browser ties the permission to the
 * user gesture, and a call from a coroutine loses it.
 */
internal fun webShareText(text: String, title: String): Unit =
    js("{ if (globalThis.__weftShare) globalThis.__weftShare.shareText(text, title); }")

/** Shares [url] through the page, with optional [text] and [title]. */
internal fun webShareLink(url: String, text: String, title: String): Unit =
    js("{ if (globalThis.__weftShare) globalThis.__weftShare.shareLink(url, text, title); }")

/** Adds one base64-encoded file to the page's pending share. */
internal fun webShareAddFile(name: String, mimeType: String, base64: String): Unit =
    js("{ if (globalThis.__weftShare) globalThis.__weftShare.addFile(name, mimeType, base64); }")

/** Shares the prepared files through the page. */
internal fun webShareFiles(title: String): Unit =
    js("{ if (globalThis.__weftShare) globalThis.__weftShare.shareFiles(title); }")

/** Copies [text] to the clipboard and records [field] for the result. */
internal fun webCopyText(text: String, field: String): Unit =
    js("{ if (globalThis.__weftShare) globalThis.__weftShare.copyText(text, field); }")

/** The page runtime's current status. */
internal fun webShareStatus(): String =
    js("globalThis.__weftShare ? globalThis.__weftShare.status() : 'failed'")

/** The page runtime's current status code. */
internal fun webShareCode(): String =
    js("globalThis.__weftShare ? globalThis.__weftShare.code() : ''")

/** The page runtime's current diagnostic message. */
internal fun webShareMessage(): String =
    js("globalThis.__weftShare ? globalThis.__weftShare.message() : ''")
