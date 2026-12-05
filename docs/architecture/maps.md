# Map APIs and provider support

`:weft-core` owns the provider-neutral map models and Compose entry point. Install one `MapPlugin`
implementation in a `Weft` runtime, then render it with `WeftMap` inside `WeftApp`.

## Camera state and commands

Create a remembered `WeftMapState` with the starting camera. It exposes the latest camera snapshot
reported by the provider and can issue move, animation, bounds-fit, and zoom commands:

~~~kotlin
val mapState = rememberWeftMapState(
    CameraPosition(target = LatLng(37.5665, 126.9780), zoom = 14f),
)

mapState.animateCamera(
    mapState.cameraPosition.copy(target = selectedPlace, zoom = 16f),
)
mapState.fitBounds(bounds, paddingDp = 48f)

WeftMap(
    state = mapState,
    onCameraChanged = { snapshot ->
        // snapshot includes position, visibleBounds, movement state, and source.
    },
)
~~~

`moveCamera` applies a position immediately; `animateCamera` changes it over the requested duration.
`fitBounds` fits a southwest/northeast rectangle with edge padding. `zoomTo`, `zoomBy`, `zoomIn`, and
`zoomOut` preserve the current target, bearing, and tilt. Camera snapshots identify whether an event
came from a user gesture or an app command. Visible bounds are nullable when a provider cannot
calculate them.

Camera commands are one-shot requests. A provider must call
`state.acknowledgeCameraCommand(command.id)` after successfully applying a command; the state holder
clears it only if that ID is still current. A failed render leaves the command available for retry,
and acknowledging an older command cannot clear a newer request. This also prevents an applied
command from running again when a native map surface is recreated.

The state holder is suitable for app-owned location-follow behavior. Collect a location flow in an
effect and issue camera commands there; the map provider does not request location permission or
choose when to follow:

~~~kotlin
LaunchedEffect(locationFlow) {
    locationFlow.collect { location ->
        mapState.animateCamera(
            mapState.cameraPosition.copy(target = location, zoom = 16f),
        )
    }
}
~~~

## Events and marker presentation

`WeftMap` provides callbacks for readiness, camera changes, map taps, long presses, and marker taps.
Marker events contain the stable marker ID from common content and the geographic tap coordinate.

`MapMarker` supports a PNG or JPEG icon as encoded bytes, a normalized image anchor, rotation,
screen-aligned or map-aligned orientation, z-index, visibility, selection, and text fields. `title`,
`snippet`, `labelText`, and `badgeText` are passed as marker text lines; `badgeText` is not a
provider-styled badge bubble. Selected markers receive provider-specific emphasis.

## Provider support

| Capability | Kakao Android | Kakao iOS | Naver Android | Naver iOS |
| --- | --- | --- | --- | --- |
| Camera commands and snapshots | Yes | Yes | Existing camera behavior | Existing camera behavior |
| Map tap, long press, marker tap callbacks | Yes | Yes | Not implemented | Not implemented |
| Marker icon, anchor, rotation, z-index, visibility, selection, and text | Yes | Yes | Existing marker behavior | Existing marker behavior |

Kakao adapters use the platform SDK camera and gesture APIs, and map common markers to Kakao labels
and POIs. The SDK references used for these adapters are [Android camera controls](https://apis.map.kakao.com/android_v2/docs/api-guide/camera/),
[Android gesture callbacks](https://apis.map.kakao.com/android_v2/docs/api-guide/gesture/),
[Android labels](https://apis.map.kakao.com/android_v2/docs/api-guide/label/label/),
[iOS map events](https://apis.map.kakao.com/ios_v2/references/Protocols/KakaoMapEventDelegate.html),
[iOS camera updates](https://apis.map.kakao.com/ios_v2/references/Classes/CameraUpdate.html),
[iOS POIs](https://apis.map.kakao.com/ios_v2/references/Classes/Poi.html), and
[iOS POI icon styles](https://apis.map.kakao.com/ios_v2/references/Classes/PoiIconStyle.html)
(reviewed 2026-11-29).

Android keeps bitmap styles attached to active labels instead of adding every marker style to the
manager's persistent style registry; its [LabelManager reference](https://apis.map.kakao.com/android_v2/reference/com/kakao/vectormap/label/LabelManager.html)
does not expose per-style removal. iOS caches `PoiStyle` entries by marker presentation and removes
them after no committed or pending-removal POI refers to them, using
[LabelLayer removal callbacks](https://apis.map.kakao.com/ios_v2/references/Classes/LabelLayer.html)
and [LabelManager.removePoiStyle](https://apis.map.kakao.com/ios_v2/references/Classes/LabelManager.html).

The `MapPlugin` renderer contract is shared, while provider support can vary across platforms.
Mobile NAVER adapters keep their existing camera and marker behavior, whereas Kakao Android/iOS and
both providers' Web/Desktop surfaces implement the full camera command, callback, and overlay
contract.

## Web (`wasmJs`) and Desktop (`jvm`) surfaces

Neither Kakao nor NAVER ships a Desktop JVM native map SDK, and Compose for Web renders onto a
canvas. Both provider leaves therefore render the vendor's official Web JavaScript SDK on Web and
Desktop:

| Surface | SDK loaded | Hosting | Key & domain registration |
| --- | --- | --- | --- |
| Kakao Web (`wasmJs`) | `dapi.kakao.com/v2/maps/sdk.js?appkey=...&autoload=false` | Fixed-position DOM `div` positioned over the Compose canvas (`onGloballyPositioned` + `boundsInWindow` divided by `LocalDensity.current.density`) | Requires `KakaoMapConfig.javascriptKey` (separate from `nativeAppKey`); browser origin must be registered as a Kakao Web domain |
| Kakao Desktop (`jvm`) | Same Kakao Maps Web JS SDK page | `:weft-webview` (`WeftWebView` + `rememberWeftWebViewStateWithHTMLData`, unkeyed) | Requires `KakaoMapConfig.javascriptKey` and a registered domain matching `KakaoMapConfig.webBaseUrl` (default `https://localhost/`) |
| NAVER Web (`wasmJs`) | `oapi.map.naver.com/openapi/v3/maps.js?ncpKeyId=...` | Fixed-position DOM `div` positioned over the Compose canvas | Uses `NaverMapConfig.ncpKeyId` (shared with mobile); browser origin must be registered as an NCP Web Service URL |
| NAVER Desktop (`jvm`) | Same NAVER Maps Web JS v3 SDK page | `:weft-webview` (`WeftWebView` + `rememberWeftWebViewStateWithHTMLData`, unkeyed) | Uses `NaverMapConfig.ncpKeyId` and a registered Web Service URL matching `NaverMapConfig.webBaseUrl` (default `https://localhost/`) |

### `webBaseUrl` and key rules

- Kakao issues separate keys per platform: `KakaoMapConfig.nativeAppKey` authorizes Android and iOS,
  while `KakaoMapConfig.javascriptKey` authorizes the Web JS SDK. Leaving `javascriptKey` blank
  keeps mobile builds working and causes Web/Desktop surfaces to display a notice card and report
  `KakaoMapException` without loading the JS SDK.
- NAVER Cloud Platform reuses `NaverMapConfig.ncpKeyId` across mobile and Web Dynamic Map.
- On Desktop, `:weft-webview` loads the generated HTML page with `webBaseUrl` as its base URL
  (`loadHTMLString:baseURL:` on macOS, WebView2 base URL on Windows). Both vendors validate the
  request origin/Referer against the domains registered for the app, so Desktop apps must register
  `webBaseUrl` (for example `https://localhost/` for local development). On Web, `webBaseUrl` is
  ignored because the browser's own origin applies.

### JavaScript bridge mechanics

Kotlin code stays free of vendor JS bindings. Each provider embeds a self-contained IIFE
(`window.__weftKakaoMap` / `window.__weftNaverMap`) that communicates over JSON:

1. **State → page**: Whenever `state.cameraPosition`, `state.cameraCommand`, or `MapContent`
   changes, Kotlin encodes a JSON payload containing the camera, any pending one-shot command
   (`move` or `fitBounds`), and all markers (with PNG/JPEG icons encoded as base64 data URLs),
   polylines, polygons, and circles (`#AARRGGBB` colors). Web passes the payload directly into the
   DOM bridge; Desktop sends it via `controller.evaluateJavaScript(...)` after `onPageFinished`.
2. **Page → Kotlin**: The JS bridge reconciles overlays by stable ID, applies camera commands, and
   pushes `ready`, `camera`, `tap`, `longPress`, `markerTap`, `command`, and `error` events into an
   in-page queue. Kotlin polls `popEvents()` every 120 ms, decodes newline-delimited JSON records,
   drops invalid/out-of-range coordinates, acknowledges succeeded commands via
   `state.acknowledgeCameraCommand(id)`, dispatches `WeftMapCallbacks`, and reports fatal errors
   once through `onError` while showing a notice card over the map area.
