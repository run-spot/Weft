package run.thespot.weft.map.kakaomap

import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftHealthCheck
import run.thespot.weft.core.WeftPlugin
import run.thespot.weft.core.map.MapContentRenderer
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.MapPlugin
import run.thespot.weft.core.map.rememberMapContent
import kotlin.reflect.KClass

/** Configuration for the Kakao Maps SDK. */
public class KakaoMapConfig {
    /** Native app key used when a platform map surface initializes the SDK. */
    public var nativeAppKey: String = ""

    /**
     * Kakao **JavaScript** key, used by the Web (`wasmJs`) DOM bridge and the Desktop web view.
     * Kakao issues one key per platform: the native app key above cannot authorize the JS SDK.
     * Blank keeps the mobile adapters working and makes the Web/Desktop surface report
     * [KakaoMapException] instead of loading a map.
     */
    public var javascriptKey: String = ""

    /**
     * Address the Desktop web page is loaded under (`loadHTMLString:baseURL:`/WebView2 base URL).
     * The JS SDK checks the page address against the domains registered for the app, so this must
     * be one of them; it is also the origin the map tiles are requested from. Ignored on Web,
     * where the browser's own origin applies.
     */
    public var webBaseUrl: String = "https://localhost/"
}

/** Kakao Maps provider for the shared Weft map capability. */
public object KakaoMap : WeftPlugin<KakaoMapConfig, MapPlugin> {
    override val type: KClass<MapPlugin> = MapPlugin::class

    override val pluginName: String = "KakaoMap"

    override fun prepare(block: KakaoMapConfig.() -> Unit): MapPlugin {
        val config = KakaoMapConfig().apply(block)
        require(config.nativeAppKey.isNotBlank()) {
            "Kakao Maps native app key must not be blank."
        }
        return KakaoMapPlugin(
            nativeAppKey = config.nativeAppKey,
            javascriptKey = config.javascriptKey,
            webBaseUrl = config.webBaseUrl,
        )
    }

    override fun install(plugin: MapPlugin, scope: Weft): Unit = Unit

    override fun healthCheck(plugin: MapPlugin): List<WeftHealthCheck> = emptyList()
}

private class KakaoMapPlugin(
    private val nativeAppKey: String,
    private val javascriptKey: String,
    private val webBaseUrl: String,
) : MapPlugin {
    override val renderer: MapContentRenderer = { state, modifier, content, callbacks, onError ->
        KakaoMapPlatformSurface(
            nativeAppKey = nativeAppKey,
            javascriptKey = javascriptKey,
            webBaseUrl = webBaseUrl,
            state = state,
            content = rememberMapContent(content),
            modifier = modifier,
            callbacks = callbacks,
            onError = onError,
        )
    }
}
