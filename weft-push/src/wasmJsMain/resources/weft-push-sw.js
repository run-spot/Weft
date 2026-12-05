/*
 * Weft push service worker.
 *
 * Serve this file at `WebPushConfig.serviceWorkerUrl` (default `/weft-push-sw.js`) from the
 * application's own origin, beside the Web build. A service worker can only be registered from the
 * origin that serves it, so `weft-push` cannot install it; copy this file into the static export of
 * the Web app. The worker runs even while the page is closed: it presents each push payload with
 * the Notifications API, forwards the raw payload to open pages so the app's `PushMessageProcessor`
 * observes it, and reports notification clicks and subscription renewals back to the page.
 *
 * The payload is the same JSON envelope the Desktop stream uses:
 * {"title": "...", "body": "...", "route": "...", "messageId": "...", "icon": "...",
 *  "silent": false, "data": {"key": "value"}}
 * The reserved `weft.*` keys are accepted as well.
 */
'use strict';

var WEFT_PUSH_ROUTE_QUERY = 'weft.push.route';

function weftPushEnvelope(text) {
  try {
    return text ? JSON.parse(text) : {};
  } catch (error) {
    return {};
  }
}

function weftPushField(envelope, name) {
  var reserved = envelope['weft.' + name];
  if (reserved !== undefined && reserved !== null) return reserved;
  if (envelope[name] !== undefined && envelope[name] !== null) return envelope[name];
  if (envelope.weft && envelope.weft[name] !== undefined && envelope.weft[name] !== null) {
    return envelope.weft[name];
  }
  if (envelope.notification && envelope.notification[name] !== undefined) {
    return envelope.notification[name];
  }
  return undefined;
}

function weftPushString(value) {
  return value === undefined || value === null ? '' : String(value);
}

function weftPushBroadcast(message) {
  if (!self.clients || !self.clients.matchAll) return Promise.resolve();
  return self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(function (list) {
    for (var index = 0; index < list.length; index++) {
      list[index].postMessage({ weftPush: message });
    }
  });
}

self.addEventListener('push', function (event) {
  var text = '';
  try {
    text = event.data ? event.data.text() : '';
  } catch (error) {
    text = '';
  }
  var envelope = weftPushEnvelope(text);
  var title = weftPushString(weftPushField(envelope, 'title')) || 'Weft';
  var body = weftPushString(weftPushField(envelope, 'body'));
  var tag = weftPushString(weftPushField(envelope, 'messageId')) || weftPushString(envelope.id);
  var icon = weftPushString(envelope.icon);
  var route = weftPushString(weftPushField(envelope, 'route'));
  var data = envelope.data && typeof envelope.data === 'object' ? JSON.stringify(envelope.data) : '{}';
  var silent = envelope.silent === true ||
    (envelope.weft && envelope.weft.silent === true);

  var options = {
    body: body,
    silent: silent,
    data: { weftPush: { id: tag, route: route, data: data } }
  };
  if (tag) options.tag = tag;
  if (icon) options.icon = icon;

  event.waitUntil(Promise.all([
    self.registration.showNotification(title, options),
    weftPushBroadcast({ kind: 'push', payload: text })
  ]));
});

self.addEventListener('notificationclick', function (event) {
  event.notification.close();
  var payload = (event.notification.data && event.notification.data.weftPush) || {};
  var route = payload.route || '';
  var messageId = payload.id || '';
  var data = payload.data || '{}';

  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(function (list) {
      for (var index = 0; index < list.length; index++) {
        var client = list[index];
        if ('focus' in client) {
          client.postMessage({
            weftPush: { kind: 'click', route: route, messageId: messageId, data: data }
          });
          return client.focus();
        }
      }
      if (self.clients.openWindow) {
        return self.clients.openWindow('/?' + WEFT_PUSH_ROUTE_QUERY + '=' + encodeURIComponent(route));
      }
      return undefined;
    })
  );
});

self.addEventListener('pushsubscriptionchange', function (event) {
  var previous = event.oldSubscription ? event.oldSubscription.options : null;
  var options = previous || { userVisibleOnly: true };
  event.waitUntil(
    self.registration.pushManager.subscribe(options).then(function (subscription) {
      var json = subscription.toJSON();
      return weftPushBroadcast({ kind: 'resubscribe', payload: json.endpoint || '' });
    }).catch(function () {
      return weftPushBroadcast({ kind: 'resubscribe', payload: '' });
    })
  );
});
