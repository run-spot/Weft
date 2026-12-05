package run.thespot.weft.map.navermap

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import run.thespot.weft.core.map.MapCameraCommand
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.MapMarkerIcon
import run.thespot.weft.core.map.WeftMapState

internal const val NAVER_MAP_EVENT_POLL_MILLIS: Long = 120L

/**
 * Shared HTML document, JavaScript runtime, and JSON wire protocol for the NAVER Maps Web
 * (`wasmJs`) DOM bridge and Desktop (`jvm`) WebView surface.
 *
 * All NAVER Maps Web JS v3 SDK interaction lives inside [runtimeScript] so Kotlin never binds
 * directly to browser or vendor JS objects; state flows into the page as JSON payloads and map
 * events return as newline-delimited JSON records via `popEvents()`.
 */
internal object NaverMapWeb {
    const val MAP_ELEMENT_ID: String = "weft-naver-map"

    private const val BASE64_ALPHABET: String =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private const val HEX_DIGITS: String = "0123456789ABCDEF"

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Self-contained IIFE registered as `window.__weftNaverMap`.
     *
     * Loads `oapi.map.naver.com/openapi/v3/maps.js?ncpKeyId=...` once per page, reconciles
     * provider-neutral overlays by stable ID, and queues serialized events for Kotlin polling.
     */
    val runtimeScript: String = """
(function() {
  if (window.__weftNaverMap) return;

  var instances = {};
  var eventQueue = [];
  var sdkState = 'idle';
  var sdkLoadedKey = '';
  var sdkFailureMessage = '';
  var sdkWaiters = [];

  function emit(record) {
    try {
      eventQueue.push(JSON.stringify(record));
    } catch (err) {
      // Ignore non-serializable records rather than breaking map interaction.
    }
  }

  function popEvents() {
    if (eventQueue.length === 0) return '';
    var joined = eventQueue.join(String.fromCharCode(10));
    eventQueue.length = 0;
    return joined;
  }

  function clampZoom(zoom) {
    var n = Math.round(Number(zoom));
    if (!isFinite(n)) return 14;
    if (n < 6) return 6;
    if (n > 21) return 21;
    return n;
  }

  function parseColor(value, fallbackColor, fallbackOpacity) {
    if (typeof value !== 'string') {
      return { color: fallbackColor, opacity: fallbackOpacity };
    }
    var hex = value.charAt(0) === '#' ? value.slice(1) : value;
    if (hex.length === 8) {
      var alpha = parseInt(hex.slice(0, 2), 16);
      if (isNaN(alpha)) {
        return { color: fallbackColor, opacity: fallbackOpacity };
      }
      return { color: '#' + hex.slice(2), opacity: alpha / 255 };
    }
    if (hex.length === 6) {
      return { color: '#' + hex, opacity: 1 };
    }
    return { color: fallbackColor, opacity: fallbackOpacity };
  }

  function resolveSdk(ok, message) {
    sdkState = ok ? 'ready' : 'failed';
    if (!ok) sdkFailureMessage = message || 'NAVER Maps Web JS v3 SDK failed to load.';
    var waiters = sdkWaiters.slice();
    sdkWaiters.length = 0;
    for (var i = 0; i < waiters.length; i++) {
      if (ok) waiters[i].onReady();
      else waiters[i].onFail(sdkFailureMessage);
    }
  }

  function loadSdk(ncpKeyId, onReady, onFail) {
    if (window.naver && window.naver.maps && window.naver.maps.Map) {
      sdkState = 'ready';
      onReady();
      return;
    }
    if (sdkState === 'loading') {
      sdkWaiters.push({ onReady: onReady, onFail: onFail });
      return;
    }
    if (sdkState === 'failed' && sdkLoadedKey === ncpKeyId) {
      onFail(sdkFailureMessage || 'NAVER Maps Web JS v3 SDK failed to load.');
      return;
    }
    sdkState = 'loading';
    sdkLoadedKey = ncpKeyId;
    sdkWaiters.push({ onReady: onReady, onFail: onFail });

    var script = document.createElement('script');
    script.async = true;
    script.src = 'https://oapi.map.naver.com/openapi/v3/maps.js?ncpKeyId=' + encodeURIComponent(ncpKeyId);
    script.onerror = function() {
      resolveSdk(false, 'Failed to load NAVER Maps Web JS v3 SDK. Verify the NCP key ID and registered web service URL.');
    };
    script.onload = function() {
      if (window.naver && window.naver.maps && window.naver.maps.Map) {
        resolveSdk(true, '');
        return;
      }
      if (window.naver && window.naver.maps && typeof window.naver.maps.onJSContentLoaded === 'function') {
        var prev = window.naver.maps.onJSContentLoaded;
        window.naver.maps.onJSContentLoaded = function() {
          try { prev(); } catch (err) { /* ignore */ }
          if (window.naver && window.naver.maps && window.naver.maps.Map) {
            resolveSdk(true, '');
          } else {
            resolveSdk(false, 'NAVER Maps Web JS v3 SDK loaded without naver.maps.Map.');
          }
        };
        return;
      }
      resolveSdk(false, 'NAVER Maps Web JS v3 SDK loaded without naver.maps.Map.');
    };
    var target = document.head || document.documentElement;
    target.appendChild(script);
  }

  function parsePayload(payload) {
    if (typeof payload === 'string') {
      return JSON.parse(payload);
    }
    if (payload && typeof payload === 'object') {
      return payload;
    }
    throw new Error('Map payload must be a JSON string or object.');
  }

  function emitCamera(inst, moving, source) {
    if (inst.destroyed || !inst.map) return;
    try {
      var center = inst.map.getCenter();
      if (!center) return;
      var record = {
        type: 'camera',
        lat: center.lat(),
        lng: center.lng(),
        zoom: inst.map.getZoom(),
        bearing: 0,
        tilt: 0,
        moving: !!moving,
        source: source
      };
      var bounds = inst.map.getBounds ? inst.map.getBounds() : null;
      if (bounds && typeof bounds.getSW === 'function' && typeof bounds.getNE === 'function') {
        var sw = bounds.getSW();
        var ne = bounds.getNE();
        if (sw && ne) {
          record.swLat = sw.lat();
          record.swLng = sw.lng();
          record.neLat = ne.lat();
          record.neLng = ne.lng();
        }
      }
      emit(record);
    } catch (err) {
      // Ignore transient camera read failures while the container is laying out.
    }
  }

  function bindLongPress(inst) {
    var container = inst.container;
    var timer = null;
    var startX = 0;
    var startY = 0;

    function clearTimer() {
      if (timer !== null) {
        clearTimeout(timer);
        timer = null;
      }
    }

    function emitAtClientPoint(clientX, clientY) {
      if (inst.destroyed || !inst.map || !inst.map.getProjection) return;
      try {
        var rect = container.getBoundingClientRect();
        var x = clientX - rect.left;
        var y = clientY - rect.top;
        var proj = inst.map.getProjection();
        var coord = proj.fromOffsetToCoord(new window.naver.maps.Point(x, y));
        if (coord) {
          emit({ type: 'longPress', lat: coord.lat(), lng: coord.lng() });
        }
      } catch (err) {
        // Ignore projection errors when coordinates are outside the map viewport.
      }
    }

    function onPointerDown(e) {
      if (e.button !== undefined && e.button !== 0) return;
      clearTimer();
      startX = e.clientX;
      startY = e.clientY;
      timer = setTimeout(function() {
        timer = null;
        emitAtClientPoint(startX, startY);
      }, 600);
    }

    function onPointerMove(e) {
      if (timer === null) return;
      var dx = e.clientX - startX;
      var dy = e.clientY - startY;
      if (Math.sqrt(dx * dx + dy * dy) > 8) {
        clearTimer();
      }
    }

    function onPointerEnd() {
      clearTimer();
    }

    function onContextMenu(e) {
      e.preventDefault();
      clearTimer();
      emitAtClientPoint(e.clientX, e.clientY);
    }

    container.addEventListener('pointerdown', onPointerDown);
    container.addEventListener('pointermove', onPointerMove);
    container.addEventListener('pointerup', onPointerEnd);
    container.addEventListener('pointercancel', onPointerEnd);
    container.addEventListener('contextmenu', onContextMenu);

    inst.cleanupListeners.push(function() {
      clearTimer();
      container.removeEventListener('pointerdown', onPointerDown);
      container.removeEventListener('pointermove', onPointerMove);
      container.removeEventListener('pointerup', onPointerEnd);
      container.removeEventListener('pointercancel', onPointerEnd);
      container.removeEventListener('contextmenu', onContextMenu);
    });
  }

  function createMarkerElement(m, onTap) {
    var root = document.createElement('div');
    root.style.position = 'absolute';
    root.style.display = 'inline-flex';
    root.style.flexDirection = 'column';
    root.style.alignItems = 'center';
    root.style.cursor = 'pointer';
    root.style.userSelect = 'none';
    root.style.pointerEvents = 'auto';

    var tooltipParts = [];
    if (m.title) tooltipParts.push(m.title);
    if (m.snippet) tooltipParts.push(m.snippet);
    if (tooltipParts.length > 0) {
      root.title = tooltipParts.join(' - ');
    }

    if (m.badge) {
      var badge = document.createElement('div');
      badge.textContent = m.badge;
      badge.style.fontSize = '10px';
      badge.style.lineHeight = '1.2';
      badge.style.padding = '1px 5px';
      badge.style.marginBottom = '2px';
      badge.style.borderRadius = '999px';
      badge.style.background = '#111827';
      badge.style.color = '#FFFFFF';
      badge.style.whiteSpace = 'nowrap';
      root.appendChild(badge);
    }

    var visual = document.createElement('div');
    visual.style.display = 'inline-flex';
    visual.style.alignItems = 'center';
    visual.style.justifyContent = 'center';
    var transforms = [];
    if (m.rotation) transforms.push('rotate(' + m.rotation + 'deg)');
    if (m.selected) transforms.push('scale(1.15)');
    if (transforms.length > 0) {
      visual.style.transform = transforms.join(' ');
    }

    if (m.icon) {
      var img = document.createElement('img');
      img.src = m.icon;
      img.alt = m.title || m.id;
      img.draggable = false;
      img.style.display = 'block';
      if (m.selected) {
        img.style.borderRadius = '6px';
        img.style.boxShadow = '0 0 0 3px rgba(3, 199, 90, 0.4)';
      }
      visual.appendChild(img);
    } else {
      var pin = document.createElement('div');
      pin.style.width = m.selected ? '20px' : '16px';
      pin.style.height = m.selected ? '20px' : '16px';
      pin.style.borderRadius = '50%';
      pin.style.background = m.selected ? '#03A94D' : '#03C75A';
      pin.style.border = '2px solid #FFFFFF';
      pin.style.boxShadow = m.selected
        ? '0 0 0 4px rgba(3, 199, 90, 0.35), 0 2px 6px rgba(0, 0, 0, 0.35)'
        : '0 2px 5px rgba(0, 0, 0, 0.35)';
      visual.appendChild(pin);
    }
    root.appendChild(visual);

    if (m.label) {
      var label = document.createElement('div');
      label.textContent = m.label;
      label.style.fontSize = '11px';
      label.style.fontWeight = '600';
      label.style.lineHeight = '1.2';
      label.style.marginTop = '2px';
      label.style.padding = '1px 5px';
      label.style.borderRadius = '4px';
      label.style.background = 'rgba(255, 255, 255, 0.92)';
      label.style.color = '#111827';
      label.style.boxShadow = '0 1px 2px rgba(0, 0, 0, 0.2)';
      label.style.whiteSpace = 'nowrap';
      root.appendChild(label);
    }

    root.addEventListener('click', function(event) {
      event.stopPropagation();
      onTap();
    });

    return root;
  }

  function createMarkerOverlay(map, markerData, element) {
    function WeftNaverMarkerOverlay() {
      this._element = element;
      this._position = new window.naver.maps.LatLng(markerData.lat, markerData.lng);
      this._anchorX = markerData.anchorX;
      this._anchorY = markerData.anchorY;
      this._zIndex = Math.round(markerData.zIndex || 0);
      this._visible = !!markerData.visible;
      this.setMap(markerData.visible ? map : null);
    }
    WeftNaverMarkerOverlay.prototype = new window.naver.maps.OverlayView();
    WeftNaverMarkerOverlay.prototype.constructor = WeftNaverMarkerOverlay;
    WeftNaverMarkerOverlay.prototype.onAdd = function() {
      var panes = this.getPanes();
      if (panes && panes.overlayImage) {
        panes.overlayImage.appendChild(this._element);
      }
    };
    WeftNaverMarkerOverlay.prototype.draw = function() {
      if (!this.getMap()) return;
      var proj = this.getProjection();
      if (!proj) return;
      var offset = proj.fromCoordToOffset(this._position);
      var el = this._element;
      el.style.display = this._visible ? 'inline-flex' : 'none';
      el.style.left = offset.x + 'px';
      el.style.top = offset.y + 'px';
      el.style.zIndex = String(this._zIndex);
      el.style.transform = 'translate(' + (-this._anchorX * 100) + '%, ' + (-this._anchorY * 100) + '%)';
    };
    WeftNaverMarkerOverlay.prototype.onRemove = function() {
      if (this._element && this._element.parentNode) {
        this._element.parentNode.removeChild(this._element);
      }
    };
    return new WeftNaverMarkerOverlay();
  }

  function removeOverlay(overlay) {
    if (!overlay) return;
    try {
      if (typeof overlay.setMap === 'function') overlay.setMap(null);
    } catch (err) {
      // Ignore cleanup errors on already-detached overlays.
    }
  }

  function reconcileContent(inst, content) {
    if (!content) return;
    var seen = {};
    var markers = content.markers || [];
    for (var i = 0; i < markers.length; i++) {
      var m = markers[i];
      var mKey = 'm:' + m.id;
      seen[mKey] = true;
      var mJson = JSON.stringify(m);
      if (inst.overlayJson[mKey] === mJson && inst.overlays[mKey]) continue;

      removeOverlay(inst.overlays[mKey]);
      (function(markerData, key, serialized) {
        var element = createMarkerElement(markerData, function() {
          emit({
            type: 'markerTap',
            markerId: markerData.id,
            lat: markerData.lat,
            lng: markerData.lng
          });
        });
        var overlay = createMarkerOverlay(inst.map, markerData, element);
        inst.overlays[key] = overlay;
        inst.overlayJson[key] = serialized;
      })(m, mKey, mJson);
    }

    var polylines = content.polylines || [];
    for (var j = 0; j < polylines.length; j++) {
      var p = polylines[j];
      var pKey = 'p:' + p.id;
      seen[pKey] = true;
      var pJson = JSON.stringify(p);
      if (inst.overlayJson[pKey] === pJson && inst.overlays[pKey]) continue;

      removeOverlay(inst.overlays[pKey]);
      var pPath = [];
      for (var pi = 0; pi < p.points.length; pi++) {
        pPath.push(new window.naver.maps.LatLng(p.points[pi].lat, p.points[pi].lng));
      }
      var pColor = parseColor(p.color, '#0B57D0', 1);
      var polyline = new window.naver.maps.Polyline({
        map: p.visible ? inst.map : null,
        path: pPath,
        strokeColor: pColor.color,
        strokeOpacity: pColor.opacity,
        strokeWeight: p.width,
        zIndex: Math.round(p.zIndex || 0)
      });
      inst.overlays[pKey] = polyline;
      inst.overlayJson[pKey] = pJson;
    }

    var polygons = content.polygons || [];
    for (var k = 0; k < polygons.length; k++) {
      var g = polygons[k];
      var gKey = 'g:' + g.id;
      seen[gKey] = true;
      var gJson = JSON.stringify(g);
      if (inst.overlayJson[gKey] === gJson && inst.overlays[gKey]) continue;

      removeOverlay(inst.overlays[gKey]);
      var gPath = [];
      for (var gi = 0; gi < g.points.length; gi++) {
        gPath.push(new window.naver.maps.LatLng(g.points[gi].lat, g.points[gi].lng));
      }
      var gFill = parseColor(g.fill, '#3366FF', 0.12);
      var gStroke = parseColor(g.stroke, '#3366FF', 0.5);
      var polygon = new window.naver.maps.Polygon({
        map: g.visible ? inst.map : null,
        paths: [gPath],
        fillColor: gFill.color,
        fillOpacity: gFill.opacity,
        strokeColor: gStroke.color,
        strokeOpacity: gStroke.opacity,
        strokeWeight: g.strokeWidth,
        zIndex: Math.round(g.zIndex || 0)
      });
      inst.overlays[gKey] = polygon;
      inst.overlayJson[gKey] = gJson;
    }

    var circles = content.circles || [];
    for (var cIdx = 0; cIdx < circles.length; cIdx++) {
      var c = circles[cIdx];
      var cKey = 'c:' + c.id;
      seen[cKey] = true;
      var cJson = JSON.stringify(c);
      if (inst.overlayJson[cKey] === cJson && inst.overlays[cKey]) continue;

      removeOverlay(inst.overlays[cKey]);
      var cFill = parseColor(c.fill, '#3366FF', 0.12);
      var cStroke = parseColor(c.stroke, '#3366FF', 0.5);
      var circle = new window.naver.maps.Circle({
        map: c.visible ? inst.map : null,
        center: new window.naver.maps.LatLng(c.lat, c.lng),
        radius: c.radius,
        fillColor: cFill.color,
        fillOpacity: cFill.opacity,
        strokeColor: cStroke.color,
        strokeOpacity: cStroke.opacity,
        strokeWeight: c.strokeWidth,
        zIndex: Math.round(c.zIndex || 0)
      });
      inst.overlays[cKey] = circle;
      inst.overlayJson[cKey] = cJson;
    }

    var existingKeys = Object.keys(inst.overlays);
    for (var r = 0; r < existingKeys.length; r++) {
      var key = existingKeys[r];
      if (!seen[key]) {
        removeOverlay(inst.overlays[key]);
        delete inst.overlays[key];
        delete inst.overlayJson[key];
      }
    }
  }

  function apply(id, payloadJson) {
    var inst = instances[id];
    if (!inst || inst.destroyed) return;
    if (!inst.ready || !inst.map) {
      inst.pendingPayload = payloadJson;
      return;
    }

    var data;
    try {
      data = parsePayload(payloadJson);
    } catch (err) {
      emit({ type: 'error', code: 'payload', message: 'Failed to parse NAVER map payload: ' + String(err) });
      return;
    }

    if (data.camera) {
      var camJson = JSON.stringify(data.camera);
      if (camJson !== inst.lastCameraJson) {
        inst.lastCameraJson = camJson;
        inst.programmaticIdle = true;
        inst.map.setCenter(new window.naver.maps.LatLng(data.camera.lat, data.camera.lng));
        inst.map.setZoom(clampZoom(data.camera.zoom), false);
      }
    }

    if (data.command && data.command.id !== inst.lastCommandId) {
      var cmd = data.command;
      inst.lastCommandId = cmd.id;
      try {
        inst.programmaticIdle = true;
        if (cmd.kind === 'move') {
          var target = new window.naver.maps.LatLng(cmd.lat, cmd.lng);
          var nextZoom = cmd.zoom !== null && cmd.zoom !== undefined
            ? clampZoom(cmd.zoom)
            : inst.map.getZoom();
          if (cmd.animated && typeof inst.map.morph === 'function') {
            inst.map.morph(target, nextZoom);
          } else {
            inst.map.setCenter(target);
            inst.map.setZoom(nextZoom, false);
          }
          emit({ type: 'command', id: cmd.id, ok: true });
        } else if (cmd.kind === 'fitBounds') {
          var sw = new window.naver.maps.LatLng(cmd.swLat, cmd.swLng);
          var ne = new window.naver.maps.LatLng(cmd.neLat, cmd.neLng);
          var bounds = new window.naver.maps.LatLngBounds(sw, ne);
          var pad = cmd.padding !== null && cmd.padding !== undefined ? Math.round(cmd.padding) : 0;
          inst.map.fitBounds(bounds, { top: pad, right: pad, bottom: pad, left: pad });
          emit({ type: 'command', id: cmd.id, ok: true });
        } else {
          var unknownMsg = 'Unsupported NAVER camera command: ' + String(cmd.kind);
          emit({ type: 'command', id: cmd.id, ok: false, message: unknownMsg });
          emit({ type: 'error', code: 'command', message: unknownMsg });
        }
      } catch (err) {
        var failMsg = 'NAVER camera command failed: ' + String(err);
        emit({ type: 'command', id: cmd.id, ok: false, message: failMsg });
        emit({ type: 'error', code: 'command', message: failMsg });
      }
    }

    reconcileContent(inst, data.content);
  }

  function destroy(id) {
    var inst = instances[id];
    if (!inst) return;
    inst.destroyed = true;
    delete instances[id];

    if (inst.resizeObserver) {
      try { inst.resizeObserver.disconnect(); } catch (err) { /* ignore */ }
      inst.resizeObserver = null;
    }

    for (var i = 0; i < inst.cleanupListeners.length; i++) {
      try { inst.cleanupListeners[i](); } catch (err) { /* ignore */ }
    }
    inst.cleanupListeners.length = 0;

    var keys = Object.keys(inst.overlays);
    for (var j = 0; j < keys.length; j++) {
      removeOverlay(inst.overlays[keys[j]]);
    }
    inst.overlays = {};
    inst.overlayJson = {};

    if (inst.map && typeof inst.map.destroy === 'function') {
      try { inst.map.destroy(); } catch (err) { /* ignore */ }
    }
    inst.map = null;

    if (inst.container) {
      inst.container.innerHTML = '';
      if (inst.container.getAttribute('data-weft-owned') === 'true' && inst.container.parentNode) {
        inst.container.parentNode.removeChild(inst.container);
      }
    }
  }

  function create(id, ncpKeyId, containerId) {
    if (instances[id]) {
      destroy(id);
    }
    var container = document.getElementById(containerId);
    if (!container) {
      emit({ type: 'error', code: 'sdk-load', message: 'NAVER map container not found: ' + containerId });
      return;
    }

    var inst = {
      id: id,
      container: container,
      map: null,
      ready: false,
      destroyed: false,
      moving: false,
      lastBoundsEmit: 0,
      pendingPayload: null,
      lastCameraJson: null,
      lastCommandId: null,
      programmaticIdle: false,
      overlays: {},
      overlayJson: {},
      resizeObserver: null,
      cleanupListeners: []
    };
    instances[id] = inst;

    loadSdk(
      ncpKeyId,
      function() {
        if (inst.destroyed) return;
        try {
          var initLat = 37.5665;
          var initLng = 126.978;
          var initZoom = 14;
          if (inst.pendingPayload !== null) {
            try {
              var buffered = parsePayload(inst.pendingPayload);
              if (buffered && buffered.camera) {
                initLat = buffered.camera.lat;
                initLng = buffered.camera.lng;
                initZoom = clampZoom(buffered.camera.zoom);
                inst.lastCameraJson = JSON.stringify(buffered.camera);
              }
            } catch (err) {
              // Fall back to default coordinates; apply() will report payload errors.
            }
          }

          var map = new window.naver.maps.Map(container, {
            center: new window.naver.maps.LatLng(initLat, initLng),
            zoom: initZoom,
            minZoom: 6,
            maxZoom: 21,
            mapTypeControl: false,
            scaleControl: true,
            logoControl: true,
            mapDataControl: false
          });
          inst.map = map;
          inst.ready = true;

          window.naver.maps.Event.addListener(map, 'dragstart', function() {
            inst.moving = true;
            emitCamera(inst, true, 'gesture');
          });
          window.naver.maps.Event.addListener(map, 'zoomstart', function() {
            inst.moving = true;
            emitCamera(inst, true, 'gesture');
          });
          window.naver.maps.Event.addListener(map, 'bounds_changed', function() {
            if (!inst.moving) return;
            var now = Date.now();
            if (now - inst.lastBoundsEmit < 100) return;
            inst.lastBoundsEmit = now;
            emitCamera(inst, true, 'gesture');
          });
          window.naver.maps.Event.addListener(map, 'idle', function() {
            inst.moving = false;
            var src = inst.programmaticIdle ? 'programmatic' : 'gesture';
            inst.programmaticIdle = false;
            emitCamera(inst, false, src);
          });
          window.naver.maps.Event.addListener(map, 'click', function(e) {
            if (!e || !e.coord) return;
            emit({
              type: 'tap',
              lat: e.coord.lat(),
              lng: e.coord.lng()
            });
          });

          bindLongPress(inst);

          if (typeof ResizeObserver !== 'undefined') {
            var observer = new ResizeObserver(function() {
              if (inst.destroyed || !inst.map) return;
              if (typeof inst.map.autoResize === 'function') {
                inst.map.autoResize();
              } else if (typeof inst.map.setSize === 'function') {
                inst.map.setSize(new window.naver.maps.Size(container.clientWidth, container.clientHeight));
              }
            });
            observer.observe(container);
            inst.resizeObserver = observer;
          }

          emit({ type: 'ready', minZoom: 6, maxZoom: 21 });
          if (inst.pendingPayload !== null) {
            var pending = inst.pendingPayload;
            inst.pendingPayload = null;
            apply(id, pending);
          }
          emitCamera(inst, false, 'programmatic');
        } catch (err) {
          emit({ type: 'error', code: 'sdk-load', message: 'Failed to initialize NAVER map: ' + String(err) });
        }
      },
      function(message) {
        if (inst.destroyed) return;
        emit({ type: 'error', code: 'sdk-load', message: message });
      }
    );
  }

  window.__weftNaverMap = {
    create: create,
    apply: apply,
    destroy: destroy,
    popEvents: popEvents
  };
})();
""".trimIndent()

    /**
     * Full HTML document hosted by the Desktop WebView.
     *
     * [ncpKeyId] is serialized as a JSON string literal (and `</` is escaped so an arbitrary
     * value cannot break out of the surrounding `<script>` tag).
     */
    fun page(ncpKeyId: String): String {
        val escapedKey = json.encodeToString(String.serializer(), ncpKeyId)
            .replace("</", "<\\/")
        return buildString {
            append("<!doctype html><html><head><meta charset=\"utf-8\">")
            append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            append("<style>html,body{margin:0;height:100%;background:#F3F4F6;overflow:hidden}")
            append('#').append(MAP_ELEMENT_ID).append("{position:absolute;inset:0}</style>")
            append("</head><body>")
            append("<div id=\"").append(MAP_ELEMENT_ID).append("\"></div>")
            append("<script>").append(runtimeScript).append("</script>")
            append("<script>window.__weftNaverMap.create('")
            append(MAP_ELEMENT_ID).append("', ").append(escapedKey).append(", '")
            append(MAP_ELEMENT_ID).append("');</script>")
            append("</body></html>")
        }
    }

    /** JavaScript expression that applies [payloadJson] to the Desktop map instance. */
    fun applyScript(payloadJson: String): String =
        "window.__weftNaverMap && window.__weftNaverMap.apply('$MAP_ELEMENT_ID', $payloadJson)"

    /** JavaScript expression evaluated on Desktop to drain queued map events. */
    const val POP_EVENTS_SCRIPT: String =
        "window.__weftNaverMap ? window.__weftNaverMap.popEvents() : ''"

    /** Serializes the current camera, pending command, and overlay snapshot to JSON. */
    fun encodePayload(state: WeftMapState, content: MapContent): String {
        val cam = state.cameraPosition
        val payload = NaverMapWebPayload(
            camera = NaverMapWebCamera(
                lat = cam.target.latitude,
                lng = cam.target.longitude,
                zoom = cam.zoom.toDouble(),
                bearing = cam.bearing.toDouble(),
                tilt = cam.tilt.toDouble(),
            ),
            command = state.cameraCommand?.let(::encodeCommand),
            content = NaverMapWebContent(
                markers = content.markers.map { marker ->
                    NaverMapWebMarker(
                        id = marker.id,
                        lat = marker.position.latitude,
                        lng = marker.position.longitude,
                        title = marker.title,
                        snippet = marker.snippet,
                        icon = marker.icon?.let(::dataUrl),
                        anchorX = marker.anchor.x.toDouble(),
                        anchorY = marker.anchor.y.toDouble(),
                        rotation = marker.rotationDegrees.toDouble(),
                        zIndex = marker.zIndex.toDouble(),
                        visible = marker.visible,
                        selected = marker.selected,
                        label = marker.labelText,
                        badge = marker.badgeText,
                    )
                },
                polylines = content.polylines.map { polyline ->
                    NaverMapWebPolyline(
                        id = polyline.id,
                        points = polyline.points.map { NaverMapWebPoint(it.latitude, it.longitude) },
                        color = colorArgbHex(polyline.color),
                        width = polyline.widthDp.toDouble(),
                        zIndex = polyline.zIndex.toDouble(),
                        visible = polyline.visible,
                    )
                },
                polygons = content.polygons.map { polygon ->
                    NaverMapWebPolygon(
                        id = polygon.id,
                        points = polygon.points.map { NaverMapWebPoint(it.latitude, it.longitude) },
                        fill = colorArgbHex(polygon.fillColor),
                        stroke = colorArgbHex(polygon.strokeColor),
                        strokeWidth = polygon.strokeWidthDp.toDouble(),
                        zIndex = polygon.zIndex.toDouble(),
                        visible = polygon.visible,
                    )
                },
                circles = content.circles.map { circle ->
                    NaverMapWebCircle(
                        id = circle.id,
                        lat = circle.center.latitude,
                        lng = circle.center.longitude,
                        radius = circle.radiusMeters,
                        fill = colorArgbHex(circle.fillColor),
                        stroke = colorArgbHex(circle.strokeColor),
                        strokeWidth = circle.strokeWidthDp.toDouble(),
                        zIndex = circle.zIndex.toDouble(),
                        visible = circle.visible,
                    )
                },
            ),
        )
        return json.encodeToString(NaverMapWebPayload.serializer(), payload)
    }

    /** Parses newline-delimited event JSON emitted by `popEvents()`, dropping malformed lines. */
    fun decodeEvents(raw: String): List<NaverMapWebEvent> {
        if (raw.isBlank()) return emptyList()
        val result = ArrayList<NaverMapWebEvent>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val parsed = runCatching {
                json.decodeFromString(NaverMapWebEvent.serializer(), trimmed)
            }.getOrNull()
            if (parsed != null) result.add(parsed)
        }
        return result
    }

    /** Encodes [icon] as a JPEG or PNG data URL by sniffing the JPEG SOI marker (`FF D8`). */
    fun dataUrl(icon: MapMarkerIcon): String {
        val bytes = icon.encodedBytes
        val mime = if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) {
            "image/jpeg"
        } else {
            "image/png"
        }
        return "data:$mime;base64,${encodeBase64(bytes)}"
    }

    /** Standard RFC 4648 base64 encoder with no extra dependency. */
    fun encodeBase64(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(BASE64_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(BASE64_ALPHABET[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) BASE64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) BASE64_ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    /** Formats [color] as `#RRGGBB`. */
    fun colorHex(color: Color): String {
        val argb = color.toArgb()
        return buildString(7) {
            append('#')
            appendByteHex((argb ushr 16) and 0xFF)
            appendByteHex((argb ushr 8) and 0xFF)
            appendByteHex(argb and 0xFF)
        }
    }

    /** Formats [color] as `#AARRGGBB` so the JS bridge can derive both color and opacity. */
    fun colorArgbHex(color: Color): String {
        val argb = color.toArgb()
        return buildString(9) {
            append('#')
            appendByteHex((argb ushr 24) and 0xFF)
            appendByteHex((argb ushr 16) and 0xFF)
            appendByteHex((argb ushr 8) and 0xFF)
            appendByteHex(argb and 0xFF)
        }
    }

    private fun StringBuilder.appendByteHex(value: Int) {
        append(HEX_DIGITS[(value ushr 4) and 0x0F])
        append(HEX_DIGITS[value and 0x0F])
    }

    private fun encodeCommand(command: MapCameraCommand): NaverMapWebCommand = when (command) {
        is MapCameraCommand.Move -> NaverMapWebCommand(
            id = command.id,
            kind = "move",
            lat = command.position.target.latitude,
            lng = command.position.target.longitude,
            zoom = command.position.zoom.toDouble(),
            bearing = command.position.bearing.toDouble(),
            tilt = command.position.tilt.toDouble(),
            animated = command.animated,
            duration = command.durationMillis,
        )

        is MapCameraCommand.FitBounds -> NaverMapWebCommand(
            id = command.id,
            kind = "fitBounds",
            animated = command.animated,
            duration = command.durationMillis,
            padding = command.paddingDp.toDouble(),
            swLat = command.bounds.southwest.latitude,
            swLng = command.bounds.southwest.longitude,
            neLat = command.bounds.northeast.latitude,
            neLng = command.bounds.northeast.longitude,
        )
    }
}

@Serializable
internal data class NaverMapWebPayload(
    val camera: NaverMapWebCamera,
    val command: NaverMapWebCommand? = null,
    val content: NaverMapWebContent,
)

@Serializable
internal data class NaverMapWebCamera(
    val lat: Double,
    val lng: Double,
    val zoom: Double,
    val bearing: Double,
    val tilt: Double,
)

@Serializable
internal data class NaverMapWebCommand(
    val id: Long,
    val kind: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val zoom: Double? = null,
    val bearing: Double? = null,
    val tilt: Double? = null,
    val animated: Boolean = false,
    val duration: Int = 0,
    val padding: Double? = null,
    val swLat: Double? = null,
    val swLng: Double? = null,
    val neLat: Double? = null,
    val neLng: Double? = null,
)

@Serializable
internal data class NaverMapWebContent(
    val markers: List<NaverMapWebMarker>,
    val polylines: List<NaverMapWebPolyline>,
    val polygons: List<NaverMapWebPolygon>,
    val circles: List<NaverMapWebCircle>,
)

@Serializable
internal data class NaverMapWebMarker(
    val id: String,
    val lat: Double,
    val lng: Double,
    val title: String? = null,
    val snippet: String? = null,
    val icon: String? = null,
    val anchorX: Double,
    val anchorY: Double,
    val rotation: Double,
    val zIndex: Double,
    val visible: Boolean,
    val selected: Boolean,
    val label: String? = null,
    val badge: String? = null,
)

@Serializable
internal data class NaverMapWebPoint(
    val lat: Double,
    val lng: Double,
)

@Serializable
internal data class NaverMapWebPolyline(
    val id: String,
    val points: List<NaverMapWebPoint>,
    val color: String,
    val width: Double,
    val zIndex: Double,
    val visible: Boolean,
)

@Serializable
internal data class NaverMapWebPolygon(
    val id: String,
    val points: List<NaverMapWebPoint>,
    val fill: String,
    val stroke: String,
    val strokeWidth: Double,
    val zIndex: Double,
    val visible: Boolean,
)

@Serializable
internal data class NaverMapWebCircle(
    val id: String,
    val lat: Double,
    val lng: Double,
    val radius: Double,
    val fill: String,
    val stroke: String,
    val strokeWidth: Double,
    val zIndex: Double,
    val visible: Boolean,
)

@Serializable
internal data class NaverMapWebEvent(
    val type: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val zoom: Double? = null,
    val bearing: Double? = null,
    val tilt: Double? = null,
    val moving: Boolean? = null,
    val source: String? = null,
    val swLat: Double? = null,
    val swLng: Double? = null,
    val neLat: Double? = null,
    val neLng: Double? = null,
    val markerId: String? = null,
    val id: Long? = null,
    val ok: Boolean? = null,
    val code: String? = null,
    val message: String? = null,
)
