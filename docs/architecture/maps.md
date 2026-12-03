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

The `MapPlugin` renderer contract is shared, while provider support can vary. Naver keeps its
existing camera and marker functionality; the new commands, callbacks, and marker styling options
are currently implemented only by the Kakao Android and iOS adapters.

Desktop (`jvm`) and Web (`wasmJs`) builds keep `:weft-map:kakaomap` and `:weft-map:navermap`
compilable in shared composition roots without loading a vendor SDK or DOM bridge. Both targets
render a plain placeholder surface and report the provider's typed exception (`KakaoMapException`
or `NaverMapException`) once through `onError`, without invoking `onReady` or rendering overlay
children. Kakao and NAVER native map SDKs remain Android and iOS only.
