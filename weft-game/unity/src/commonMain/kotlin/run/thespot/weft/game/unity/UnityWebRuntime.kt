package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameMessage

/**
 * The JavaScript half of the WebGL bridge, shared by the Web DOM canvas and the Desktop web view.
 *
 * The page owns everything browser-specific: it loads the Unity loader script, calls
 * `createUnityInstance` on a canvas, forwards `SendMessage`, and queues reports for Kotlin to poll.
 * Kotlin never holds a JS object: it installs [source] once, then exchanges plain strings - a JSON
 * configuration going in through [bootScript] and newline-delimited JSON records coming out through
 * [popEventsScript]. That is the same shape the Kakao map bridge uses, so both targets share one
 * protocol and the Desktop side can drive it through `evaluateJavaScript`.
 *
 * ## Unity to Weft (the `.jslib` contract)
 *
 * A Unity WebGL build talks back through `Assets/Plugins/WebGL/WeftUnity.jslib`:
 *
 * ```javascript
 * mergeInto(LibraryManager.library, {
 *   WeftUnity_ReportReady: function () {
 *     if (window.__weftUnity) window.__weftUnity.reportReady();
 *   },
 *   WeftUnity_ReportProgress: function (progress) {
 *     if (window.__weftUnity) window.__weftUnity.reportProgress(progress);
 *   },
 *   WeftUnity_ReportError: function (message) {
 *     if (window.__weftUnity) window.__weftUnity.reportError(UTF8ToString(message));
 *   },
 *   WeftUnity_ReportMessage: function (target, method, payload) {
 *     if (window.__weftUnity) {
 *       window.__weftUnity.reportMessage(
 *         UTF8ToString(target), UTF8ToString(method), UTF8ToString(payload));
 *     }
 *   }
 * });
 * ```
 *
 * and C# declares the matching entry points:
 *
 * ```csharp
 * public static class WeftUnityWebBridge {
 *     [System.Runtime.InteropServices.DllImport("__Internal")]
 *     private static extern void WeftUnity_ReportReady();
 *     [System.Runtime.InteropServices.DllImport("__Internal")]
 *     private static extern void WeftUnity_ReportProgress(float progress);
 *     [System.Runtime.InteropServices.DllImport("__Internal")]
 *     private static extern void WeftUnity_ReportError(string message);
 *     [System.Runtime.InteropServices.DllImport("__Internal")]
 *     private static extern void WeftUnity_ReportMessage(string target, string method, string payload);
 *
 *     public static void ReportReady() => WeftUnity_ReportReady();
 *     public static void ReportProgress(float progress) => WeftUnity_ReportProgress(progress);
 *     public static void ReportError(string message) => WeftUnity_ReportError(message);
 *     public static void ReportMessage(string target, string method, string payload) =>
 *         WeftUnity_ReportMessage(target, method, payload);
 * }
 * ```
 *
 * The same file compiles for Web and Desktop because both run the same WebGL build.
 */
internal object UnityWebRuntime {
    /** Global the runtime installs itself under; a `.jslib` and a hosting page both call it. */
    const val GLOBAL_NAME: String = "__weftUnity"

    /** Canvas id the generated Desktop page creates. */
    const val CANVAS_ID: String = "weft-unity-canvas"

    /** How often a surface drains the runtime's report queue, in milliseconds. */
    const val EVENT_POLL_MILLIS: Long = 100L

    /**
     * Idempotent browser runtime installed as `window.__weftUnity`.
     *
     * It keeps one instance per page because a WebGL build binds GL state and an audio context to
     * its canvas; a second live instance would fight it for both. Installing it twice is a no-op,
     * which lets the Desktop surface inject it into a page it did not generate.
     */
    val source: String = """
(function () {
  if (window.__weftUnity) return;

  var DEFAULT_ERROR = 'The Unity WebGL build reported an error.';

  var host = {
    instance: null,
    canvasId: '',
    config: null,
    queue: [],
    maxQueue: 256,
    loading: false,
    disposed: false,
    pauseGameObject: '',
    pauseMethod: 'Pause',
    resumeMethod: 'Resume'
  };
  window.__weftUnity = host;

  function emit(record) {
    try {
      if (host.queue.length >= host.maxQueue) host.queue.shift();
      host.queue.push(JSON.stringify(record));
    } catch (error) {
      // A record that cannot be serialized would freeze the queue behind it; drop it instead.
    }
  }

  function fail(message) {
    emit({ type: 'error', message: String(message || DEFAULT_ERROR) });
  }

  function findLoader(url) {
    var scripts = document.querySelectorAll('script[data-weft-unity-loader]');
    for (var index = 0; index < scripts.length; index++) {
      if (scripts[index].getAttribute('data-weft-unity-loader') === url) return scripts[index];
    }
    return null;
  }

  function loadLoader(url, onLoaded) {
    var existing = findLoader(url);
    if (existing) {
      if (typeof window.createUnityInstance === 'function') onLoaded();
      else existing.addEventListener('load', onLoaded);
      return;
    }
    var script = document.createElement('script');
    script.src = url;
    script.setAttribute('data-weft-unity-loader', url);
    script.onload = onLoaded;
    script.onerror = function () {
      host.loading = false;
      fail('The Unity loader could not be loaded from ' + url);
    };
    (document.head || document.documentElement).appendChild(script);
  }

  function start(canvas, config) {
    if (typeof window.createUnityInstance !== 'function') {
      loadLoader(config.loaderUrl, function () {
        if (typeof window.createUnityInstance !== 'function') {
          host.loading = false;
          fail('The Unity loader ran but did not define createUnityInstance.');
          return;
        }
        start(canvas, config);
      });
      return;
    }
    var createConfig = {
      dataUrl: config.dataUrl,
      frameworkUrl: config.frameworkUrl,
      codeUrl: config.codeUrl
    };
    if (config.streamingAssetsUrl) createConfig.streamingAssetsUrl = config.streamingAssetsUrl;
    if (config.companyName) createConfig.companyName = config.companyName;
    if (config.productName) createConfig.productName = config.productName;
    if (config.productVersion) createConfig.productVersion = config.productVersion;
    window.createUnityInstance(canvas, createConfig, function (progress) {
      var value = Number(progress);
      emit({ type: 'loading', progress: isFinite(value) ? value : null });
    }).then(function (instance) {
      host.instance = instance;
      host.loading = false;
      emit({ type: 'ready' });
    }).catch(function (error) {
      host.loading = false;
      fail((error && error.message) ? error.message : 'Unity WebGL could not start.');
    });
  }

  host.popEvents = function () {
    if (host.queue.length === 0) return '';
    var joined = host.queue.join(String.fromCharCode(10));
    host.queue.length = 0;
    return joined;
  };

  host.reportReady = function () {
    emit({ type: 'ready' });
  };

  host.reportProgress = function (progress) {
    var value = Number(progress);
    emit({ type: 'loading', progress: isFinite(value) ? value : null });
  };

  host.reportError = function (message) {
    emit({ type: 'error', message: String(message || '') });
  };

  host.reportMessage = function (target, method, payload) {
    emit({
      type: 'message',
      target: String(target || ''),
      method: String(method || ''),
      payload: payload === null || payload === undefined ? '' : String(payload)
    });
  };

  host.boot = function (canvasId, configJson) {
    var config;
    try {
      config = typeof configJson === 'string' ? JSON.parse(configJson) : configJson;
    } catch (error) {
      fail('The Unity WebGL configuration is not valid JSON.');
      return false;
    }
    if (!config || !config.loaderUrl || !config.dataUrl ||
        !config.frameworkUrl || !config.codeUrl) {
      fail('The Unity WebGL configuration needs loaderUrl, dataUrl, frameworkUrl, and codeUrl.');
      return false;
    }
    host.disposed = false;
    host.config = config;
    host.canvasId = canvasId || host.canvasId;
    host.pauseGameObject = config.pauseGameObject || '';
    host.pauseMethod = config.pauseMethod || 'Pause';
    host.resumeMethod = config.resumeMethod || 'Resume';
    if (host.instance) {
      emit({ type: 'ready' });
      return true;
    }
    if (host.loading) return true;
    var canvas = document.getElementById(host.canvasId);
    if (!canvas) {
      fail('The Unity WebGL canvas is not in the document.');
      return false;
    }
    host.loading = true;
    start(canvas, config);
    return true;
  };

  host.adopt = function (canvasId) {
    if (host.instance) {
      emit({ type: 'ready' });
      return true;
    }
    var candidate = window.unityInstance || window.__weftUnityInstance || null;
    if (!candidate || typeof candidate.SendMessage !== 'function') return false;
    host.instance = candidate;
    host.disposed = false;
    host.canvasId = canvasId || host.canvasId;
    emit({ type: 'ready' });
    return true;
  };

  host.send = function (target, method, payload) {
    if (!host.instance) return false;
    try {
      host.instance.SendMessage(
        String(target),
        String(method),
        payload === null || payload === undefined ? '' : String(payload)
      );
      return true;
    } catch (error) {
      fail('Unity could not deliver "' + method + '" to "' + target + '".');
      return false;
    }
  };

  host.pause = function () {
    var instance = host.instance;
    if (!instance) return;
    try {
      if (typeof instance.SetPause === 'function') {
        instance.SetPause(true);
        return;
      }
    } catch (error) {
      // Fall through to the next best-effort pause.
    }
    try {
      if (instance.Module && typeof instance.Module.pause === 'function') {
        instance.Module.pause();
        return;
      }
    } catch (error) {
      // Fall through to the game's own pause method.
    }
    try {
      if (host.pauseGameObject) {
        instance.SendMessage(host.pauseGameObject, host.pauseMethod, '');
      }
    } catch (error) {
      // Unity WebGL has no portable pause; leaving the loop running is the documented outcome.
    }
  };

  host.resume = function () {
    var instance = host.instance;
    if (!instance) return;
    try {
      if (typeof instance.SetPause === 'function') {
        instance.SetPause(false);
        return;
      }
    } catch (error) {
      // Fall through to the next best-effort resume.
    }
    try {
      if (instance.Module && typeof instance.Module.resume === 'function') {
        instance.Module.resume();
        return;
      }
    } catch (error) {
      // Fall through to the game's own resume method.
    }
    try {
      if (host.pauseGameObject) {
        instance.SendMessage(host.pauseGameObject, host.resumeMethod, '');
      }
    } catch (error) {
      // See host.pause.
    }
  };

  host.quit = function () {
    if (host.disposed) return;
    host.disposed = true;
    var instance = host.instance;
    host.instance = null;
    host.loading = false;
    if (instance && typeof instance.Quit === 'function') {
      try {
        instance.Quit();
      } catch (error) {
        // A build that already stopped cannot stop twice; the canvas is released either way.
      }
    }
    var loader = document.querySelector('script[data-weft-unity-loader]');
    while (loader) {
      if (loader.parentNode) loader.parentNode.removeChild(loader);
      loader = document.querySelector('script[data-weft-unity-loader]');
    }
  };
})();
"""

    /** JavaScript expression that drains the runtime queue; an empty string means no report. */
    const val POP_EVENTS_SCRIPT: String =
        "window.__weftUnity ? window.__weftUnity.popEvents() : ''"

    /** JavaScript expression that pauses the build, best effort. */
    const val PAUSE_SCRIPT: String = "if (window.__weftUnity) { window.__weftUnity.pause(); }"

    /** JavaScript expression that resumes the build, best effort. */
    const val RESUME_SCRIPT: String = "if (window.__weftUnity) { window.__weftUnity.resume(); }"

    /** JavaScript expression that stops the build and removes its loader script. */
    const val QUIT_SCRIPT: String = "if (window.__weftUnity) { window.__weftUnity.quit(); }"

    /**
     * JavaScript expression that delivers [message] to the running build.
     *
     * Every field goes through [jsStringLiteral], so a payload that contains a quote, a backslash, a
     * newline, or `</script>` cannot end the string and run as code in the page or the web view.
     * The expression evaluates to `true` when Unity accepted the message, and the caller reports a
     * delivery failure as `WeftGameState.Error` instead of losing it silently.
     */
    fun sendMessageScript(message: WeftGameMessage): String = buildString {
        append("window.__weftUnity ? window.__weftUnity.send(")
        append(jsStringLiteral(message.target))
        append(", ")
        append(jsStringLiteral(message.method))
        append(", ")
        append(jsStringLiteral(message.payload))
        append(") : false")
    }

    /**
     * JavaScript expression that boots the build from [configJson] on the canvas [canvasId].
     *
     * The configuration is inserted as a quoted literal instead of object source, so the page needs
     * only `JSON.parse` and a value that arrived from the app cannot inject code.
     */
    fun bootScript(configJson: String, canvasId: String = CANVAS_ID): String =
        "if (window.__weftUnity) { window.__weftUnity.boot(" +
            jsStringLiteral(canvasId) + ", " + jsStringLiteral(configJson) + "); }"

    /** JavaScript expression that adopts the instance a hosted page already started, if any. */
    fun adoptScript(canvasId: String = CANVAS_ID): String =
        "window.__weftUnity ? window.__weftUnity.adopt(" + jsStringLiteral(canvasId) + ") : false"

    /**
     * JavaScript expression that reports [message] as a build failure.
     *
     * Used when the surface itself can tell the build will not arrive - a hosted page that exposed
     * no instance, for example - so the state reaches the HUD through the same queue as a report
     * from the game.
     */
    fun reportErrorScript(message: String): String =
        "if (window.__weftUnity) { window.__weftUnity.reportError(" + jsStringLiteral(message) + "); }"

    /**
     * The generated Desktop page: a full-window canvas, the runtime, and the boot call.
     *
     * The page is loaded with [UnityWebConfig.documentBaseUrl] as its base URL so the build's
     * `fetch` calls stay same-origin. The boot call runs after the runtime script, so the page
     * needs no inline JavaScript from the app.
     */
    fun page(config: UnityWebConfig): String = buildString {
        append("<!doctype html><html><head><meta charset=\"utf-8\">")
        append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        append("<style>html,body{margin:0;height:100%;background:#111827;overflow:hidden}")
        append('#').append(CANVAS_ID).append("{display:block;width:100%;height:100%;background:#000}")
        append("</style></head><body>")
        append("<canvas id=\"").append(CANVAS_ID).append("\"></canvas>")
        append("<script>").append(source).append("</script>")
        append("<script>")
        append(bootScript(config.createInstanceConfigJson()))
        append("</script></body></html>")
    }

    /**
     * Quotes [value] as a JavaScript string literal.
     *
     * Control characters, the two Unicode line separators, and the three HTML-significant
     * characters are escaped, so the literal is safe both in a `evaluateJavaScript` call and inside
     * a `<script>` element of a generated page.
     */
    fun jsStringLiteral(value: String): String = buildString(value.length + 2) {
        append('"')
        for (character in value) {
            when (character) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '<' -> append("\\u003C")
                '>' -> append("\\u003E")
                '&' -> append("\\u0026")
                '\u2028' -> append("\\u2028")
                '\u2029' -> append("\\u2029")
                else -> if (character < ' ' || character == '\u007F') {
                    append("\\u")
                    append(character.code.toString(16).padStart(4, '0'))
                } else {
                    append(character)
                }
            }
        }
        append('"')
    }
}
