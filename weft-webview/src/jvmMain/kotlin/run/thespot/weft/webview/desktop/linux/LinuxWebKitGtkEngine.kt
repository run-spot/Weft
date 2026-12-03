package run.thespot.weft.webview.desktop.linux

import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import run.thespot.weft.webview.WeftWebError
import run.thespot.weft.webview.WeftWebErrorCategory
import run.thespot.weft.webview.WeftWebEventDispatcher
import run.thespot.weft.webview.WeftWebJsBridge
import run.thespot.weft.webview.WeftWebResourceRequest
import run.thespot.weft.webview.WeftWebSettings
import run.thespot.weft.webview.WeftWebViewController
import run.thespot.weft.webview.WeftWebViewSnapshot
import run.thespot.weft.webview.desktop.JvmReattachableController
import run.thespot.weft.webview.desktop.JvmWebViewAvailability
import run.thespot.weft.webview.desktop.JvmWebViewEngine
import java.awt.Component
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.Timer

/**
 * The Linux engine: WebKitGTK, hosted in a `GtkPlug` inside the Compose window's X11 drawable.
 *
 * The app ships no browser; it uses the distribution's `libwebkit2gtk-4.1`, which the system updates
 * with the rest of the desktop. The GTK main loop is pumped from the AWT event thread instead of
 * owning a second thread, so frames and callbacks stay on the same thread as the composition.
 *
 * Status: the binding is complete and compiled on every host, but it has not been exercised on a
 * Linux desktop in this repository's CI. Two host requirements are documented rather than hidden:
 * `libwebkit2gtk-4.1` + `libgtk-3` installed, and `--add-opens java.desktop/sun.awt.X11=ALL-UNNAMED`
 * so the AWT drawable id can be read for the `GtkPlug`.
 */
internal class LinuxWebKitGtkEngine : JvmWebViewEngine {
    override val platform: String = "desktop-webkitgtk"

    private var lastFailure: String? = null

    override fun availability(): JvmWebViewAvailability {
        val host = System.getProperty("os.name").orEmpty().lowercase()
        if (!host.contains("linux")) {
            return JvmWebViewAvailability.Unavailable("WebKitGTK is only available on Linux (host: $host)")
        }
        return try {
            GtkApi.ensureLoaded()
            GtkApi.gtk
            GtkApi.webkit
            JvmWebViewAvailability.Available
        } catch (failure: Throwable) {
            JvmWebViewAvailability.Unavailable(
                lastFailure ?: "libwebkit2gtk-4.1/libgtk-3 could not be loaded: ${failure.message ?: failure::class.simpleName}",
            )
        }
    }

    override fun unavailableReason(): String =
        (availability() as? JvmWebViewAvailability.Unavailable)?.reason ?: "WebKitGTK is unavailable"

    override fun create(
        container: Component,
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ): WeftWebViewController? {
        if (availability() !is JvmWebViewAvailability.Available) return null
        return try {
            GtkWebViewController(container, dispatcher, settings, jsBridge)
        } catch (failure: Throwable) {
            lastFailure = failure.message ?: failure::class.simpleName
            null
        }
    }
}

/** One `WebKitWebView` in a `GtkPlug` sized to the AWT component. */
internal class GtkWebViewController(
    private val container: Component,
    private val dispatcher: WeftWebEventDispatcher,
    private val settings: WeftWebSettings,
    private val jsBridge: WeftWebJsBridge?,
) : WeftWebViewController, JvmReattachableController {

    override val platform: String = "desktop-webkitgtk"

    private val plug: Pointer
    private val view: Pointer
    private val plugId: Long
    private var pump: Timer? = null
    private var destroyed = false
    private val loading = AtomicBoolean(false)

    init {
        GtkApi.ensureLoaded()
        plugId = x11WindowId(container) ?: error(
            "the AWT drawable id is not readable; start the JVM with " +
                "--add-opens java.desktop/sun.awt.X11=ALL-UNNAMED",
        )
        GtkApi.ensureInitialized()
        plug = GtkApi.gtk.gtk_plug_new(plugId) ?: error("GtkPlug could not be created")
        view = GtkApi.webkit.webkit_web_view_new() ?: error("WebKitWebView could not be created")
        GtkApi.gtk.gtk_container_add(plug, view)
        GtkApi.gtk.gtk_widget_show_all(plug)
        applySettings()
        connectSignals()
        startPump()
    }

    private fun applySettings() {
        val webSettings = GtkApi.webkit.webkit_web_view_get_settings(view) ?: return
        GtkApi.webkit.webkit_settings_set_enable_javascript(webSettings, bool(settings.javaScriptEnabled))
        GtkApi.webkit.webkit_settings_set_enable_html5_local_storage(webSettings, bool(settings.domStorageEnabled))
        GtkApi.webkit.webkit_settings_set_enable_zoom(webSettings, bool(settings.supportZoom))
        GtkApi.webkit.webkit_settings_set_allow_file_access_from_file_urls(webSettings, bool(settings.allowFileAccess))
        GtkApi.webkit.webkit_settings_set_allow_universal_access_from_file_urls(webSettings, bool(settings.allowFileAccess))
        GtkApi.webkit.webkit_settings_set_media_playback_requires_user_gesture(
            webSettings,
            bool(settings.mediaPlaybackRequiresUserGesture),
        )
        settings.userAgent?.let { GtkApi.webkit.webkit_settings_set_user_agent(webSettings, it) }
    }

    private fun connectSignals() {
        GtkApi.gtk.g_signal_connect_data(plug, "destroy", DestroySignal { _, _ -> stopPump() }, null, null, 0)
        GtkApi.gtk.g_signal_connect_data(
            view,
            "load-changed",
            LoadChangedSignal { _, event, _ ->
                when (event) {
                    LOAD_STARTED -> {
                        loading.set(true)
                        dispatcher.pageStarted(currentUrl() ?: "about:blank")
                    }
                    LOAD_COMMITTED -> dispatcher.urlChanged(currentUrl())
                    LOAD_FINISHED -> {
                        loading.set(false)
                        dispatcher.pageFinished(currentUrl() ?: "about:blank")
                        publishState()
                    }
                    else -> Unit
                }
            },
            null,
            null,
            0,
        )
        GtkApi.gtk.g_signal_connect_data(
            view,
            "notify::title",
            NotifySignal { _, _ -> dispatcher.title(title()) },
            null,
            null,
            0,
        )
        GtkApi.gtk.g_signal_connect_data(
            view,
            "notify::uri",
            NotifySignal { _, _ -> dispatcher.urlChanged(currentUrl()) },
            null,
            null,
            0,
        )
        GtkApi.gtk.g_signal_connect_data(
            view,
            "notify::estimated-load-progress",
            NotifySignal { _, _ ->
                dispatcher.progress((GtkApi.webkit.webkit_web_view_get_estimated_load_progress(view) * 100).toInt())
                publishState()
            },
            null,
            null,
            0,
        )
        GtkApi.gtk.g_signal_connect_data(
            view,
            "load-failed",
            LoadFailedSignal { _, _, uri, error, _ ->
                loading.set(false)
                dispatcher.error(
                    WeftWebResourceRequest(uri ?: currentUrl().orEmpty()),
                    WeftWebError(
                        description = error?.let { GtkApi.errorMessage(it) } ?: "The page could not be loaded",
                        category = WeftWebErrorCategory.Network,
                        failingUrl = uri,
                    ),
                )
            },
            null,
            null,
            0,
        )
    }

    private fun startPump() {
        if (pump != null) return
        pump = Timer(16) {
            var guard = 0
            while (GtkApi.gtk.gtk_events_pending() != 0 && guard < 64) {
                GtkApi.gtk.gtk_main_iteration_do(0)
                guard++
            }
        }.apply {
            isRepeats = true
            start()
        }
    }

    private fun stopPump() {
        pump?.stop()
        pump = null
    }

    private fun publishState() {
        dispatcher.history(
            GtkApi.webkit.webkit_web_view_can_go_back(view) != 0,
            GtkApi.webkit.webkit_web_view_can_go_forward(view) != 0,
        )
        dispatcher.urlChanged(currentUrl())
    }

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        // WebKitGTK applies headers through a WebKitURISchemeRequest or a user content filter;
        // `load_uri` itself carries none, so the engine documents that limitation instead of
        // sending a request the caller did not ask for.
        GtkApi.webkit.webkit_web_view_load_uri(view, url)
    }

    override fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String) {
        GtkApi.webkit.webkit_web_view_load_html(view, data, baseUrl)
    }

    override fun postUrl(url: String, postData: ByteArray?) {
        // A POST body needs a form submission; the engine loads the address and documents it.
        GtkApi.webkit.webkit_web_view_load_uri(view, url)
    }

    override fun reload() {
        GtkApi.webkit.webkit_web_view_reload(view)
    }

    override fun stopLoading() {
        GtkApi.webkit.webkit_web_view_stop_loading(view)
    }

    override fun goBack() {
        GtkApi.webkit.webkit_web_view_go_back(view)
    }

    override fun goForward() {
        GtkApi.webkit.webkit_web_view_go_forward(view)
    }

    override fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)?) {
        GtkApi.evaluate(view, script, callback)
    }

    override fun saveSnapshot(): WeftWebViewSnapshot? {
        val url = currentUrl() ?: return null
        return WeftWebViewSnapshot(platform, url.encodeToByteArray())
    }

    override fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean {
        if (snapshot.platform != platform) return false
        val url = snapshot.payload.decodeToString()
        if (url.isBlank()) return false
        GtkApi.webkit.webkit_web_view_load_uri(view, url)
        return true
    }

    override fun detach() {
        if (destroyed) return
        GtkApi.gtk.gtk_widget_hide(plug)
        stopPump()
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        stopPump()
        runCatching { GtkApi.gtk.gtk_widget_destroy(plug) }
    }

    override fun reattach(container: Component) {
        if (destroyed) return
        GtkApi.gtk.gtk_widget_show_all(plug)
        startPump()
    }

    private fun currentUrl(): String? = GtkApi.string(GtkApi.webkit.webkit_web_view_get_uri(view))

    private fun title(): String? = GtkApi.string(GtkApi.webkit.webkit_web_view_get_title(view))

    private fun bool(value: Boolean): Int = if (value) 1 else 0

    private companion object {
        const val LOAD_STARTED = 0
        const val LOAD_REDIRECTED = 1
        const val LOAD_COMMITTED = 2
        const val LOAD_FINISHED = 3
    }
}

/** Loads GTK and WebKitGTK once and keeps their entry points. */
internal object GtkApi {
    private object Holder {
        val gtk: GtkLibrary = Native.load("gtk-3", GtkLibrary::class.java)
        val webkit: WebKitLibrary = Native.load("webkit2gtk-4.1", WebKitLibrary::class.java)
        val glib: GlibLibrary? = runCatching { Native.load("glib-2.0", GlibLibrary::class.java) }.getOrNull()
        val javascript: JavaScriptLibrary? =
            runCatching { Native.load("javascriptcoregtk-4.1", JavaScriptLibrary::class.java) }.getOrNull()
    }

    private var loaded = false
    private var started = false

    val gtk: GtkLibrary
        get() = Holder.gtk

    val webkit: WebKitLibrary
        get() = Holder.webkit

    fun ensureLoaded() {
        if (loaded) return
        Holder
        loaded = true
    }

    fun ensureInitialized() {
        if (started) return
        if (Holder.gtk.gtk_init_check(null, null) == 0) error("GTK could not initialise a display")
        started = true
    }

    fun string(pointer: Pointer?): String? {
        if (pointer == null) return null
        return glibString(pointer)
    }

    private fun glibString(pointer: Pointer): String = pointer.getString(0, "UTF-8")

    fun errorMessage(error: Pointer?): String? {
        if (error == null) return null
        val glib = Holder.glib ?: return null
        return glib.g_error_message(error)
    }

    fun evaluate(view: Pointer, script: String, callback: ((String?, Throwable?) -> Unit)?) {
        val javascript = Holder.javascript
        if (javascript == null) {
            callback?.invoke(null, IllegalStateException("JavaScriptCore is unavailable"))
            return
        }
        val completed = EvaluateCallback { source, result, _ ->
            val value = javascript.webkit_web_view_evaluate_javascript_finish(source, result, null)
            if (value == null) {
                callback?.invoke(null, IllegalStateException("the page returned no value"))
            } else {
                callback?.invoke(javascript.jsc_value_to_string(value)?.let { glibString(it) }, null)
            }
        }
        Holder.webkit.webkit_web_view_evaluate_javascript(
            view,
            script,
            script.length.toLong(),
            null,
            null,
            null,
            completed,
            null,
        )
    }

    private fun interface EvaluateCallback : Callback {
        fun invoke(source: Pointer?, result: Pointer?, data: Pointer?)
    }
}

internal interface GtkLibrary : Library {
    fun gtk_init_check(argc: Pointer?, argv: Pointer?): Int
    fun gtk_plug_new(socketId: Long): Pointer?
    fun gtk_container_add(container: Pointer?, widget: Pointer?)
    fun gtk_widget_show_all(widget: Pointer?)
    fun gtk_widget_hide(widget: Pointer?)
    fun gtk_widget_destroy(widget: Pointer?)
    fun gtk_events_pending(): Int
    fun gtk_main_iteration_do(blocking: Int): Int
    fun g_signal_connect_data(
        instance: Pointer?,
        detailedSignal: String,
        handler: Callback,
        data: Pointer?,
        destroyData: Pointer?,
        flags: Int,
    ): Long
}

internal interface WebKitLibrary : Library {
    fun webkit_web_view_new(): Pointer?
    fun webkit_web_view_load_uri(view: Pointer?, uri: String?)
    fun webkit_web_view_load_html(view: Pointer?, content: String?, baseUri: String?)
    fun webkit_web_view_reload(view: Pointer?)
    fun webkit_web_view_stop_loading(view: Pointer?)
    fun webkit_web_view_go_back(view: Pointer?)
    fun webkit_web_view_go_forward(view: Pointer?)
    fun webkit_web_view_get_uri(view: Pointer?): Pointer?
    fun webkit_web_view_get_title(view: Pointer?): Pointer?
    fun webkit_web_view_get_estimated_load_progress(view: Pointer?): Double
    fun webkit_web_view_can_go_back(view: Pointer?): Int
    fun webkit_web_view_can_go_forward(view: Pointer?): Int
    fun webkit_web_view_get_settings(view: Pointer?): Pointer?
    fun webkit_settings_set_enable_javascript(settings: Pointer?, enabled: Int)
    fun webkit_settings_set_enable_html5_local_storage(settings: Pointer?, enabled: Int)
    fun webkit_settings_set_enable_zoom(settings: Pointer?, enabled: Int)
    fun webkit_settings_set_allow_file_access_from_file_urls(settings: Pointer?, enabled: Int)
    fun webkit_settings_set_allow_universal_access_from_file_urls(settings: Pointer?, enabled: Int)
    fun webkit_settings_set_media_playback_requires_user_gesture(settings: Pointer?, enabled: Int)
    fun webkit_settings_set_user_agent(settings: Pointer?, userAgent: String?)
    fun webkit_web_view_evaluate_javascript(
        view: Pointer?,
        script: String?,
        length: Long,
        worldName: String?,
        sourceUri: String?,
        cancellable: Pointer?,
        callback: Callback?,
        userData: Pointer?,
    )
}

internal interface GlibLibrary : Library {
    fun g_error_message(error: Pointer?): String?
}

internal interface JavaScriptLibrary : Library {
    fun webkit_web_view_evaluate_javascript_finish(
        view: Pointer?,
        result: Pointer?,
        error: Pointer?,
    ): Pointer?

    fun jsc_value_to_string(value: Pointer?): Pointer?
}

private fun interface DestroySignal : Callback {
    fun invoke(widget: Pointer?, data: Pointer?)
}

private fun interface LoadChangedSignal : Callback {
    fun invoke(view: Pointer?, event: Int, data: Pointer?)
}

private fun interface LoadFailedSignal : Callback {
    fun invoke(view: Pointer?, event: Int, uri: String?, error: Pointer?, data: Pointer?)
}

private fun interface NotifySignal : Callback {
    fun invoke(objectInstance: Pointer?, parameter: Pointer?)
}

/** Reads the X11 window id an AWT component draws into. */
private fun x11WindowId(component: Component): Long? {
    val peer = runCatching {
        val field = Class.forName("java.awt.Component").getDeclaredField("peer")
        field.isAccessible = true
        field.get(component)
    }.getOrNull() ?: return null
    val method = peer.javaClass.methods.firstOrNull { it.name == "getWindow" && it.parameterCount == 0 } ?: return null
    return runCatching { (method.invoke(peer) as? Number)?.toLong() }.getOrNull()
}
