package run.thespot.weft.game.unity

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * WebGL build a Web or Desktop surface boots when no Android or iOS player is available.
 *
 * A Unity WebGL export is an output folder with four files - a loader script, a data file, a
 * framework script, and the WebAssembly code - plus an optional `StreamingAssets` directory. This
 * configuration carries those addresses so the library can host the build without knowing how the
 * app serves it: a CDN, a local HTTP server, or the app's own static assets all work.
 *
 * ```kotlin
 * install(UnityGame) {
 *     web.loaderUrl = "https://cdn.example.com/game/Build/game.loader.js"
 *     web.dataUrl = "https://cdn.example.com/game/Build/game.data"
 *     web.frameworkUrl = "https://cdn.example.com/game/Build/game.framework.js"
 *     web.codeUrl = "https://cdn.example.com/game/Build/game.wasm"
 * }
 * ```
 *
 * Leave every value empty to keep the previous behavior: Desktop and Web report
 * [run.thespot.weft.core.game.WeftGameState.Unsupported] with the settings this configuration is
 * missing. Android and iOS ignore this block entirely because they link their own player.
 *
 * Unity's WebGL runtime fetches `dataUrl`, `frameworkUrl`, and `codeUrl` with `fetch`, so the page
 * that hosts the canvas must share their origin or the server must send CORS headers. A build
 * loaded from `file://` cannot start; serve it over `http` or `https`.
 */
public class UnityWebConfig {
    /**
     * Address of the build's `<name>.loader.js`, the script that defines `createUnityInstance`.
     *
     * The Web target loads it as a `<script>` element; Desktop derives its document base from it
     * when [webBaseUrl] is empty, so the data, framework, and code requests stay same-origin.
     */
    public var loaderUrl: String = ""

    /** Address of the build's `<name>.data` (scene and asset payload). */
    public var dataUrl: String = ""

    /** Address of the build's `<name>.framework.js` (Unity runtime glue). */
    public var frameworkUrl: String = ""

    /** Address of the build's `<name>.wasm` module. */
    public var codeUrl: String = ""

    /**
     * Address of the build's `StreamingAssets` directory, when the export ships one.
     *
     * Empty leaves it out of the `createUnityInstance` configuration, which then uses the build's
     * default relative path.
     */
    public var streamingAssetsUrl: String = ""

    /**
     * Address of a page that already hosts the Unity build, instead of the four build files.
     *
     * Desktop loads this URL in its web view and adopts the build the page started. The page must
     * cooperate with the Weft runtime: either include [UnityWebRuntime.source] and call
     * `window.__weftUnity.boot(canvasId, configJson)`, or assign the instance Unity's
     * `createUnityInstance` resolves to `window.unityInstance`. A page that exposes neither is
     * reported as [run.thespot.weft.core.game.WeftGameState.Error] with that instruction.
     *
     * The Web target mounts the build on its own canvas and ignores this value, because a page
     * inside the app's own document would hide the Weft surface it is meant to fill.
     */
    public var hostingUrl: String = ""

    /**
     * Base address of the document Desktop generates for the four build files.
     *
     * The generated page loads the build with `fetch`, so its document needs a real origin. When
     * this is empty, Desktop uses the directory of [loaderUrl]; an absolute `webBaseUrl` keeps a
     * build served from a CDN working. The Web target ignores it because the app's own document
     * already supplies the origin.
     */
    public var webBaseUrl: String = ""

    /** `companyName` passed to Unity; a diagnostic value the build may report. */
    public var companyName: String = ""

    /** `productName` passed to Unity; a diagnostic value the build may report. */
    public var productName: String = ""

    /** `productVersion` passed to Unity; a diagnostic value the build may report. */
    public var productVersion: String = ""

    /**
     * Game object that receives pause and resume, for builds that implement their own pause.
     *
     * Unity WebGL has no portable pause call, so a paused surface mutes nothing by itself. With a
     * game object named here, [run.thespot.weft.core.game.WeftGameController.pause] and
     * [run.thespot.weft.core.game.WeftGameController.resume] send [pauseMethod] and [resumeMethod]
     * to it; without one they stay best effort and leave the game loop running, exactly like a
     * Unity version without `pause()` on Android.
     */
    public var pauseGameObject: String = ""

    /** Method [pauseGameObject] receives when the surface pauses. */
    public var pauseMethod: String = "Pause"

    /** Method [pauseGameObject] receives when the surface resumes. */
    public var resumeMethod: String = "Resume"

    /** Whether [hostingUrl] names a page instead of the four build files. */
    public val hasHostingPage: Boolean
        get() = hostingUrl.isNotBlank()

    /**
     * The first build setting this configuration is missing, or `null` when the four build files
     * are all set.
     *
     * The name is the property an app must fill in, so a startup log or an unsupported surface can
     * point at the exact line instead of saying "Unity is not configured".
     */
    public fun missingBuildSetting(): String? = when {
        loaderUrl.isBlank() -> "loaderUrl"
        dataUrl.isBlank() -> "dataUrl"
        frameworkUrl.isBlank() -> "frameworkUrl"
        codeUrl.isBlank() -> "codeUrl"
        else -> null
    }

    /**
     * Whether a Web or Desktop surface can boot a build from this configuration.
     *
     * A [hostingUrl] alone is enough; otherwise all four build files must be set. A preview or a
     * test that never runs a game leaves the block empty and gets the unsupported placeholder.
     */
    public fun isConfigured(): Boolean = hasHostingPage || missingBuildSetting() == null

    /**
     * Document base Desktop loads its generated page with, or `null` when it cannot derive one.
     *
     * [webBaseUrl] wins when set. Otherwise the directory of an absolute [loaderUrl] is used
     * (`https://cdn/Build/game.loader.js` becomes `https://cdn/Build/`), which keeps the build's
     * `fetch` calls same-origin. A relative loader URL yields `null`: the page is then loaded
     * without a base and the caller must supply one.
     */
    public fun documentBaseUrl(): String? {
        if (webBaseUrl.isNotBlank()) return webBaseUrl
        val loader = loaderUrl.trim()
        val schemeEnd = loader.indexOf("://")
        if (schemeEnd < 0) return null
        val authorityStart = schemeEnd + 3
        val lastSlash = loader.lastIndexOf('/')
        return if (lastSlash < authorityStart) loader + "/" else loader.substring(0, lastSlash + 1)
    }

    /**
     * JSON object handed to `createUnityInstance` as its second argument.
     *
     * The page parses it with `JSON.parse`, so a URL or product name with a quote, a backslash, or
     * a newline cannot break the script that starts the build.
     */
    internal fun createInstanceConfigJson(): String =
        weftUnityJson.encodeToString(UnityCreateInstanceConfig.serializer(), toPayload())

    private fun toPayload(): UnityCreateInstanceConfig = UnityCreateInstanceConfig(
        loaderUrl = loaderUrl,
        dataUrl = dataUrl,
        frameworkUrl = frameworkUrl,
        codeUrl = codeUrl,
        streamingAssetsUrl = streamingAssetsUrl.takeIf { it.isNotBlank() },
        companyName = companyName.takeIf { it.isNotBlank() },
        productName = productName.takeIf { it.isNotBlank() },
        productVersion = productVersion.takeIf { it.isNotBlank() },
        pauseGameObject = pauseGameObject.takeIf { it.isNotBlank() },
        pauseMethod = pauseMethod.takeIf { it.isNotBlank() },
        resumeMethod = resumeMethod.takeIf { it.isNotBlank() },
    )
}

/**
 * Wire shape of one `createUnityInstance` call.
 *
 * Kept separate from [UnityWebConfig] so a mutable property added later cannot change the JSON a
 * running page expects, and so the encoded field names stay visible next to the JavaScript runtime
 * that reads them.
 */
@Serializable
internal data class UnityCreateInstanceConfig(
    val loaderUrl: String,
    val dataUrl: String,
    val frameworkUrl: String,
    val codeUrl: String,
    val streamingAssetsUrl: String? = null,
    val companyName: String? = null,
    val productName: String? = null,
    val productVersion: String? = null,
    val pauseGameObject: String? = null,
    val pauseMethod: String? = null,
    val resumeMethod: String? = null,
)

/**
 * JSON codec shared by the WebGL configuration and the browser bridge.
 *
 * `explicitNulls = false` keeps an unset product field out of the payload, so the page keeps
 * Unity's own default instead of receiving an empty string.
 */
internal val weftUnityJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}
