@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.push

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/**
 * JavaScript bridge for browser notifications and the Web Push subscription.
 *
 * The browser APIs this module needs are asynchronous promises (`serviceWorker.register`,
 * `pushManager.subscribe`, `Notification.requestPermission`). Kotlin/Wasm does not expose those
 * promises directly, so the state they resolve into lives in one JavaScript object on `globalThis`
 * (`__weftWebPush`), and Kotlin reads that state as a JSON string or polls an event inbox. The same
 * approach keeps the browser API out of `commonMain` and lets the runtime be tested on the JVM
 * through [PushPayloadCodec] rather than through the browser.
 *
 * All functions here forward to a single JS expression; values are interpolated as JS values, not
 * as source text, so notification text needs no escaping.
 */

private const val NOTIFICATION_PERMISSION_GRANTED = "granted"
private const val NOTIFICATION_PERMISSION_DENIED = "denied"
private const val NOTIFICATION_PERMISSION_DEFAULT = "default"
private const val NOTIFICATION_PERMISSION_UNSUPPORTED = "unsupported"

/** Installs the JavaScript runtime object once per page. */
internal fun installWebPushRuntime(): Unit = js(
    """{
        if (globalThis.__weftWebPush) return;
        var inbox = [];
        var state = {
            supported: false,
            permission: 'unsupported',
            status: 'idle',
            endpoint: '',
            p256dh: '',
            auth: '',
            error: ''
        };
        var registration = null;
        var listening = false;

        function decodeBase64Url(value) {
            if (!value) return null;
            var normalized = value.replace(/-/g, '+').replace(/_/g, '/');
            while (normalized.length % 4 !== 0) normalized += '=';
            var binary = atob(normalized);
            var bytes = new Uint8Array(binary.length);
            for (var i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
            return bytes;
        }

        function support() {
            return typeof Notification !== 'undefined' &&
                'serviceWorker' in navigator &&
                typeof PushManager !== 'undefined';
        }

        function attach() {
            if (listening || !('serviceWorker' in navigator)) return;
            navigator.serviceWorker.addEventListener('message', function (event) {
                var data = event.data;
                if (!data || !data.weftPush) return;
                inbox.push(data.weftPush);
            });
            listening = true;
        }

        function subscriptionState() {
            return JSON.stringify(state);
        }

        function subscribe(workerUrl, scope, vapidKey) {
            state.status = 'subscribing';
            state.error = '';
            state.endpoint = '';
            state.p256dh = '';
            state.auth = '';
            if (!support()) {
                state.status = 'failed';
                state.error = 'This browser exposes no Notification, Service Worker, or Push API.';
                return;
            }
            attach();
            navigator.serviceWorker.register(workerUrl, { scope: scope })
                .then(function () { return navigator.serviceWorker.ready; })
                .then(function (ready) {
                    registration = ready;
                    var options = { userVisibleOnly: true };
                    var key = decodeBase64Url(vapidKey);
                    if (key) options.applicationServerKey = key;
                    return ready.pushManager.subscribe(options);
                })
                .then(function (subscription) {
                    var json = subscription.toJSON();
                    state.endpoint = json.endpoint || '';
                    state.p256dh = (json.keys && json.keys.p256dh) || '';
                    state.auth = (json.keys && json.keys.auth) || '';
                    state.status = 'subscribed';
                })
                .catch(function (error) {
                    state.status = 'failed';
                    state.error = String(error && error.message ? error.message : error);
                });
        }

        function unsubscribe() {
            state.status = 'unsubscribing';
            state.error = '';
            if (!support()) {
                state.status = 'idle';
                state.endpoint = '';
                return;
            }
            navigator.serviceWorker.ready
                .then(function (ready) { return ready.pushManager.getSubscription(); })
                .then(function (subscription) {
                    if (!subscription) return true;
                    return subscription.unsubscribe();
                })
                .then(function () {
                    state.status = 'idle';
                    state.endpoint = '';
                    state.p256dh = '';
                    state.auth = '';
                })
                .catch(function (error) {
                    state.status = 'failed';
                    state.error = String(error && error.message ? error.message : error);
                });
        }

        function readyRegistration() {
            if (registration) return Promise.resolve(registration);
            return navigator.serviceWorker.ready.then(function (ready) {
                registration = ready;
                return ready;
            });
        }

        // `serviceWorker.ready` never settles when no worker is registered, so a caller that shows
        // a notification before `register()` would wait forever. Race it with a short timeout and
        // fall back to the page-level Notification constructor.
        function readyRegistrationOrNull() {
            return Promise.race([
                readyRegistration(),
                new Promise(function (resolve) {
                    setTimeout(function () { resolve(null); }, 1500);
                })
            ]).catch(function () { return null; });
        }

        function show(id, title, body, route, dataJson, silent) {
            if (typeof Notification === 'undefined' || Notification.permission !== 'granted') return;
            var options = {
                body: body || '',
                tag: id,
                silent: !!silent,
                data: { weftPush: { id: id, route: route || '', data: dataJson || '{}' } }
            };
            if (!('serviceWorker' in navigator)) {
                new Notification(title || '', options);
                return;
            }
            readyRegistrationOrNull()
                .then(function (ready) {
                    if (!ready) {
                        new Notification(title || '', options);
                        return;
                    }
                    return ready.showNotification(title || '', options);
                })
                .catch(function () { new Notification(title || '', options); });
        }

        function cancel(id) {
            if (!('serviceWorker' in navigator)) return;
            readyRegistrationOrNull()
                .then(function (ready) { return ready ? ready.getNotifications({ tag: id }) : []; })
                .then(function (list) { for (var i = 0; i < list.length; i++) list[i].close(); })
                .catch(function () {});
        }

        function cancelAll() {
            if (!('serviceWorker' in navigator)) return;
            readyRegistrationOrNull()
                .then(function (ready) { return ready ? ready.getNotifications() : []; })
                .then(function (list) { for (var i = 0; i < list.length; i++) list[i].close(); })
                .catch(function () {});
        }

        function requestPermission() {
            if (typeof Notification === 'undefined') return;
            Notification.requestPermission().then(function (permission) {
                state.permission = permission;
            }).catch(function (error) {
                state.error = String(error && error.message ? error.message : error);
            });
        }

        function permission() {
            if (typeof Notification === 'undefined') return 'unsupported';
            return Notification.permission || 'default';
        }

        function launchRoute() {
            try {
                var params = new URLSearchParams(window.location.search);
                return params.get('weft.push.route') || '';
            } catch (error) {
                return '';
            }
        }

        globalThis.__weftWebPush = {
            supported: function () {
                state.supported = support();
                state.permission = permission();
                return state.supported;
            },
            permission: permission,
            requestPermission: requestPermission,
            subscribe: subscribe,
            unsubscribe: unsubscribe,
            state: subscriptionState,
            show: show,
            cancel: cancel,
            cancelAll: cancelAll,
            launchRoute: launchRoute,
            popEvents: function () {
                var out = inbox.splice(0, inbox.length);
                return JSON.stringify(out);
            }
        };
        state.supported = support();
        state.permission = permission();
        attach();
    }""",
)

internal fun webPushSupported(): Boolean = js("globalThis.__weftWebPush ? globalThis.__weftWebPush.supported() : false")

/** `granted`, `denied`, `default`, or `unsupported`. */
internal fun webPushPermission(): String =
    js("globalThis.__weftWebPush ? globalThis.__weftWebPush.permission() : 'unsupported'")

internal fun webPushRequestPermission(): Unit =
    js("{ if (globalThis.__weftWebPush) globalThis.__weftWebPush.requestPermission(); }")

internal fun webPushSubscribe(workerUrl: String, scope: String, vapidKey: String): Unit =
    js("{ if (globalThis.__weftWebPush) globalThis.__weftWebPush.subscribe(workerUrl, scope, vapidKey); }")

internal fun webPushUnsubscribe(): Unit =
    js("{ if (globalThis.__weftWebPush) globalThis.__weftWebPush.unsubscribe(); }")

/** JSON snapshot: `supported`, `permission`, `status`, `endpoint`, `p256dh`, `auth`, `error`. */
internal fun webPushState(): String =
    js("globalThis.__weftWebPush ? globalThis.__weftWebPush.state() : '{}'")

internal fun webPushPopEvents(): String =
    js("globalThis.__weftWebPush ? globalThis.__weftWebPush.popEvents() : '[]'")

internal fun webPushShow(
    id: String,
    title: String,
    body: String,
    route: String,
    dataJson: String,
    silent: Boolean,
): Unit = js("{ if (globalThis.__weftWebPush) globalThis.__weftWebPush.show(id, title, body, route, dataJson, silent); }")

internal fun webPushCancel(id: String): Unit =
    js("{ if (globalThis.__weftWebPush) globalThis.__weftWebPush.cancel(id); }")

internal fun webPushCancelAll(): Unit =
    js("{ if (globalThis.__weftWebPush) globalThis.__weftWebPush.cancelAll(); }")

internal fun webPushLaunchRouteFromUrl(): String =
    js("globalThis.__weftWebPush ? globalThis.__weftWebPush.launchRoute() : ''")

/** Maps `Notification.permission` onto the common status model. */
internal fun permissionStatusFromBrowser(permission: String): PushPermissionStatus = when (permission) {
    NOTIFICATION_PERMISSION_GRANTED -> PushPermissionStatus.GRANTED
    NOTIFICATION_PERMISSION_DENIED -> PushPermissionStatus.DENIED
    NOTIFICATION_PERMISSION_DEFAULT -> PushPermissionStatus.NOT_DETERMINED
    NOTIFICATION_PERMISSION_UNSUPPORTED -> PushPermissionStatus.UNAVAILABLE
    else -> PushPermissionStatus.UNAVAILABLE
}
