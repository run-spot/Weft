package run.thespot.weft.map.navermap

import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftHealthCheck
import run.thespot.weft.core.WeftPlugin
import run.thespot.weft.core.map.MapContentRenderer
import run.thespot.weft.core.map.MapPlugin
import run.thespot.weft.core.map.rememberMapContent
import kotlin.reflect.KClass

/** Configuration for the NAVER Maps SDK. */
public class NaverMapConfig {
    /** NAVER Cloud Platform key ID registered for the Android package, iOS bundle ID, or Web Dynamic Map domain. */
    public var ncpKeyId: String = ""

    /**
     * Address the Desktop web page is loaded under (`loadHTMLString:baseURL:`/WebView2 base URL).
     * The JS SDK checks the page address against the domains registered for the app, so this must
     * be one of them; it is also the origin the map tiles are requested from. Ignored on Web,
     * where the browser's own origin applies.
     */
    public var webBaseUrl: String = "https://localhost/"
}

/** NAVER Maps provider for the shared Weft map capability. */
public object NaverMap : WeftPlugin<NaverMapConfig, MapPlugin> {
    override val type: KClass<MapPlugin> = MapPlugin::class

    override val pluginName: String = "NaverMap"

    override fun prepare(block: NaverMapConfig.() -> Unit): MapPlugin {
        val config = NaverMapConfig().apply(block)
        require(config.ncpKeyId.isNotBlank()) {
            "NAVER Maps NCP key ID must not be blank."
        }
        return NaverMapPlugin(
            ncpKeyId = config.ncpKeyId,
            webBaseUrl = config.webBaseUrl,
        )
    }

    override fun install(plugin: MapPlugin, scope: Weft): Unit = Unit

    override fun healthCheck(plugin: MapPlugin): List<WeftHealthCheck> = emptyList()
}

private class NaverMapPlugin(
    private val ncpKeyId: String,
    private val webBaseUrl: String,
) : MapPlugin {
    override val renderer: MapContentRenderer = { state, modifier, content, callbacks, onError ->
        NaverMapPlatformSurface(
            ncpKeyId = ncpKeyId,
            webBaseUrl = webBaseUrl,
            state = state,
            content = rememberMapContent(content),
            modifier = modifier,
            callbacks = callbacks,
            onError = onError,
        )
    }
}
