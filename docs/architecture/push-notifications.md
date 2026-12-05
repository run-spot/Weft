# Push notifications

`:weft-push` gives an app one push contract on four platforms. Android and iOS register with Firebase Cloud Messaging (FCM), normalize its payloads into a common message, run a shared processing policy, and present the result through Android or Apple APIs. Desktop (JVM) presents notifications with the operating system's own presenter and can read a remote notification stream when the app configures one. Web (`wasmJs`) presents browser notifications and receives Web Push through a service worker and `PushManager`, with no WebSocket of its own. Platform permissions, Firebase project setup, the Xcode extension target, the served service worker, the VAPID key, and notification tap navigation stay at the app boundary.

One `FirebasePush` install covers every platform a shared composition root targets:

~~~kotlin
val weft = Weft {
    install(FirebasePush) {
        messageProcessor = AppPushPolicy
        desktop {
            streamUrl = "https://api.example.com/push/desktop/events"
            applicationName = "Example"
        }
        web {
            vapidPublicKey = "BEl6..."
            serviceWorkerUrl = "/weft-push-sw.js"
        }
    }
}
~~~

## Common contract

Install the provider through the Weft runtime:

~~~kotlin
val weft = Weft {
    install(FirebasePush)
}

val push = weft.get<PushPlugin>()
~~~

For a multi-module app using Koin, `weft-push` publishes a discovered contribution so the app can
aggregate it with the other capabilities. It uses `DefaultPushMessageProcessor` unless the app
provides a `PushMessageProcessor` definition, which keeps app-specific message policy outside the
library. See the [shared contribution assembly](library-modules.md#plugin-installation-model).

`PushPlugin.registrationId` is a `StateFlow<PushRegistrationId?>`. Collect it and upload changed identifiers to the app's backend. Firebase's recommended identifier is a Firebase Installation ID (FID); do not log or treat it as a user credential. `register()` requests provider registration and the ID arrives through the state flow. `unregister()` disables the current FCM registration, clears the local value, and does not delete the FID or an app-server record.

`PushPlugin.notifications` is a hot `Flow<PushNotification>` without replay. A collector sees messages delivered while it is collecting. Notifications are not persisted across process death, and tapping a system notification is not replayed as a received event. The model contains the provider message ID, type, alert title/body, route, timestamp, and string-valued custom data when supplied.

The iOS adapter pins Firebase Apple SDK 13.2.0. Its official Swift package manifest requires Xcode 26.2 or later, which includes Swift 6.2.3; the Apple CI job selects Xcode 26.2 on the `macos-26` runner. ([Firebase package manifest](https://github.com/firebase/firebase-ios-sdk/blob/13.2.0/Package.swift), reviewed 2026-11-26; [GitHub macOS 26 runner image](https://github.com/actions/runner-images/blob/main/images/macos/macos-26-arm64-Readme.md), reviewed 2026-11-26.)

`PushRemoteMessage` is the normalized input to `PushMessageProcessor`. `DefaultPushMessageProcessor` displays a message when it has a non-blank title or body and ignores payloads without visible text. Configure an app-specific common policy through `FirebasePush { messageProcessor = ... }`. A processor can route message types, choose a channel/group, change displayed text, or ignore the message. The result is a `PushNotificationRequest`; `PushPlugin.showNotification`, `cancelNotification`, and `cancelAllNotifications` use the platform notification service.

The reserved FCM data keys are `weft.messageId`, `weft.type`, `weft.title`, `weft.body`, `weft.route`, and `weft.sentAt`. Pass custom string fields as `weft.data.<key>`; adapters remove that prefix before passing the custom map to common code. Other non-reserved string data fields are also preserved. The sending backend owns constructing this payload; this client library does not send FCM messages.

`permissionStatus()` reads OS authorization without prompting. The common statuses preserve iOS provisional and App Clip ephemeral authorization. The app owns when and how it asks permission: Android uses its Activity Result launcher for `POST_NOTIFICATIONS` on Android 13+, while iOS may call `FirebasePush.requestNotificationPermission()` from app-owned consent UI. A denied iOS permission must be changed in Settings.

Cancelling a Flow collector stops delivery to that collector. Cancelling `register()` or `unregister()` stops waiting for the native callback, but does not cancel work already accepted by Firebase. FCM may auto-register again on a later launch unless the app disables auto-initialization.

## Android

The library adds `WeftFirebaseMessagingService`, the FID registration metadata, and the `POST_NOTIFICATIONS` permission declaration to the Android merged manifest. It forwards registration changes to the common API, normalizes messages, runs the common processor, and displays `Display` results through `NotificationManager`. The notification service creates the request's channel, uses the app icon, and attaches route/type/custom data to the launch intent. It skips visual presentation if the user has disabled notifications or denied Android 13+ permission. `firebase-messaging` is an Android-only runtime dependency. Android apps should have one `com.google.firebase.MESSAGING_EVENT` service. If the app needs its own subclass, remove the library's service declaration and register only the subclass:

~~~xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">
    <application>
        <service
            android:name="run.thespot.weft.push.WeftFirebaseMessagingService"
            tools:node="remove" />
        <service
            android:name="com.example.app.AppFirebaseMessagingService"
            android:exported="false">
            <intent-filter>
                <action android:name="com.google.firebase.MESSAGING_EVENT" />
            </intent-filter>
        </service>
    </application>
</manifest>
~~~

`AppFirebaseMessagingService` extends `WeftFirebaseMessagingService` and calls `super` from any overridden callback.

The app still owns Firebase setup: add its `google-services.json`, apply Google's Services Gradle plugin, and let Firebase initialize before using the provider. If customizing the service, use the manifest removal and app subclass shown above, then call `super` from overridden callbacks.

Android 13 and newer require a runtime `POST_NOTIFICATIONS` grant for visible notifications. Use the platform's Activity Result API from the app UI; `permissionStatus()` only reports the current state. Before API 33, notifications can still be disabled by the user or by individual notification channels.

When an FCM `notification` payload arrives in the background, Firebase displays it directly and bypasses `onMessageReceived`, so the common processor cannot change or suppress it. Data messages and foreground messages reach the service and use the common processor and local notification service. To apply the same policy before display in the background, send Android data-only messages and keep the callback work short. A system-tray tap opens the configured activity; the app reads the `weft.push.*` intent extras to navigate.

## iOS

Apple delivery uses APNs underneath FCM. Bundle the Firebase `GoogleService-Info.plist`, call `FirebasePush.configure()` on the main thread before constructing the Weft runtime, enable the Push Notifications capability, configure an APNs authentication key in Firebase, and call `registerForRemoteNotifications()` from the app lifecycle. Set `FirebaseMessagingInstallationIdEnabled` to `YES` in the app's `Info.plist` so `register()` and the messaging delegate use FIDs. `FirebasePush` owns `FIRMessaging.delegate` for registration updates; collect `registrationId` instead of assigning a competing messaging delegate. The app keeps its `UNUserNotificationCenterDelegate`; pass its payload to the common processor:

~~~kotlin
val decision = FirebasePush.onNotificationReceived(notification.request.content.userInfo)
if (decision is PushMessageDecision.Display) {
    pushPlugin.showNotification(decision.notification)
}
~~~

The helper emits the normalized message and returns the common display/ignore decision. For a transformed foreground notification, enqueue the returned request with `showNotification` and suppress the original presentation to avoid showing both. The app handles tap navigation from the normalized route/data fields. `FirebasePushNotificationProcessor` exposes the same processor to an iOS extension.

If the app disables Firebase delegate swizzling, forward the APNs device token to `FirebasePush.onApnsTokenRegistered(deviceToken)` from its app-delegate callback.

A `UNNotificationServiceExtension` is an app-owned Xcode target, not a target a KMP library can add to a consuming app. The sample at [`weft-push/src/iosExtension/NotificationServiceExtension.swift`](../../weft-push/src/iosExtension/NotificationServiceExtension.swift) calls the common Kotlin processor and applies its result to APNs content. Add the file to an extension target and link the generated `WeftPush` framework to that target. The extension runs only for alert payloads with `mutable-content: 1`; the sending backend must set that APNs flag for background content processing. FCM also requires this extension for image notifications. A normal FCM alert without content modification or images does not need an extension.

The extension process is separate from the app process. It starts with the default processor; if an app supplies custom policy, configure the same common `PushMessageProcessor` implementation on its `FirebasePushNotificationProcessor` instance in the extension. If the extension ignores a message, it clears the mutable alert content. Silent notifications do not invoke this extension.

The first iOS adapter uses Firebase Apple SDK 13.2.0 and therefore targets iOS 15 or later. It imports Firebase Messaging through Kotlin's SwiftPM integration. Kotlin documents this SwiftPM import feature as Alpha; linking `WeftPush` into a Notification Service Extension, an Xcode consumer build, and physical-device push checks remain release gates.

## Desktop (JVM)

Desktop JVM has no FCM SDK, so the adapter keeps the same `PushPlugin` contract and uses the host's own notification presenter:

| Host | Presenter | Behaviour |
| --- | --- | --- |
| macOS | `osascript -e 'display notification ...'` | `osascript` must exist. macOS may mute an app even though the command succeeds and AppleScript cannot query that state, so `permissionStatus()` reports `GRANTED` once the command answers. A delivered banner cannot be dismissed from AppleScript, so `cancelNotification` and `cancelAllNotifications` are no-ops. |
| Windows | PowerShell toast (`-EncodedCommand`) | Needs Windows PowerShell with the WinRT toast types. Title and body are XML-escaped, the script is Base64 UTF-16LE, so no shell quoting is involved. A toast cannot be dismissed from a script, so cancellation is a no-op. |
| Linux | `notify-send --print-id` | Requires a graphical session (`DISPLAY`, `WAYLAND_DISPLAY`, or `DBUS_SESSION_BUS_ADDRESS`). `cancelNotification` closes the id `notify-send` printed through `gdbus call ... org.freedesktop.Notifications.CloseNotification`; without `gdbus` the notification stays on screen. |
| other or headless | none | `permissionStatus()` reports `UNAVAILABLE` and presentation is a no-op, so a CI machine never fails an app startup. |

~~~kotlin
val push = weft.get<PushPlugin>()
push.showNotification(
    PushNotificationRequest(id = "build-42", title = "Build finished", body = "3 min 12 s"),
)
~~~

`permissionStatus()` reports only `GRANTED` or `UNAVAILABLE` on Desktop: no desktop OS exposes a queryable notification authorization state to a library, and claiming `DENIED`, `NOT_DETERMINED`, `PROVISIONAL`, or `EPHEMERAL` would invent information.

A Desktop app that wants remote notifications without Firebase sets a stream URL:

~~~kotlin
install(FirebasePush) {
    desktop {
        streamUrl = "https://api.example.com/push/desktop/events"
        headers = mapOf("Authorization" to "Bearer $desktopToken")
        streamProtocol = PushStreamProtocol.AUTO // https => SSE, ws/wss => WebSocket
        presentStreamNotifications = true
    }
}
~~~

`register()` opens the stream in the background; `unregister()` stops it. Each notification is one JSON envelope in a Server-Sent Events `data` field or one WebSocket text frame:

~~~json
{
  "messageId": "m-1",
  "type": "build",
  "title": "Build finished",
  "body": "3 min 12 s",
  "route": "/runs/42",
  "sentAt": "2026-12-05T12:00:00Z",
  "data": { "runId": "42" }
}
~~~

The reserved FCM keys (`weft.title`, `weft.body`, `weft.type`, `weft.route`, `weft.messageId`, `weft.sentAt`, `weft.data.*`) are accepted with the same meaning, so one backend can address mobile and Desktop with one payload. Custom data is the scalar content of `data` plus scalar top-level fields; objects and arrays are dropped rather than turned into notification text. A payload that is not an object, or carries `weft.local: "true"`, is ignored.

Every payload runs through `PushMessageProcessor` exactly as on mobile: the normalized message is emitted on `notifications`, and a `Display` decision is also presented by the OS presenter. `presentStreamNotifications = false` keeps the flow but lets the app decide presentation itself. The stream reconnects with exponential backoff from `reconnectDelayMillis` up to `maxReconnectDelayMillis`; a non-2xx response or a closed connection is retried instead of surfacing an exception into the app. `weft-push` never writes to the stream and never creates a socket unless a URL is configured. Because no provider assigns an installation id on this path, `registrationId` stays `null` on Desktop; the app server identifies the client by the URL and headers it issued.

## Web (wasmJs)

Web uses the browser's own push stack: the Notifications API for presentation, a service worker that runs while the page is closed, and `PushManager` for a Web Push subscription. No WebSocket or long poll is involved.

~~~kotlin
install(FirebasePush) {
    web {
        vapidPublicKey = "BEl6..."          // application server's VAPID public key, Base64 URL-safe
        serviceWorkerUrl = "/weft-push-sw.js"
        serviceWorkerScope = "/"
    }
}
~~~

1. **Serve the worker.** Copy [`weft-push/src/wasmJsMain/resources/weft-push-sw.js`](../../weft-push/src/wasmJsMain/resources/weft-push-sw.js) into the Web app's static output at `serviceWorkerUrl`. A service worker can only be registered from the origin that serves it, so the library cannot install it; the file is the contract.
2. **Request permission from a gesture.** `register()` asks when `requestPermissionOnRegister` is set and the browser has not decided yet, but browsers only show the prompt inside a user gesture. Apps that need a reliable prompt call `FirebasePush.requestNotificationPermission()` from a button press and then `register()`.
3. **Subscribe.** `register()` registers the worker, waits for `ready`, calls `pushManager.subscribe({ userVisibleOnly = true, applicationServerKey = VAPID })`, and reports the subscription endpoint as `PushRegistrationId`. `FirebasePush.webPushSubscription()` returns the endpoint plus the `p256dh` and `auth` keys the sending server needs; `PushRegistrationId` itself stays a single opaque value so the common contract does not grow browser types. A missing VAPID key, a denied permission, or an insecure context surfaces as `PushException` carrying the browser message, and the local identifier is cleared.
4. **Receive.** The service worker displays the push payload and forwards the raw text to open pages. While a page is open, the runtime decodes the same envelope, runs `PushMessageProcessor`, and emits it on `notifications` without showing it a second time. `unregister()` drops the `PushManager` subscription; the worker stays registered in the browser.
5. **Clicks.** A notification click arrives through `FirebasePush.webPushClicks` (`WebPushClick` with `route`, `messageId`, and custom data) when a page is open. With no page open the worker opens `/?weft.push.route=<route>`, which `FirebasePush.webPushLaunchRoute()` reads on a cold start.

`permissionStatus()` maps `Notification.permission`: `granted` → `GRANTED`, `denied` → `DENIED`, `default` → `NOT_DETERMINED`. A browser without `Notification`, `ServiceWorker`, or `PushManager` — and a page outside a secure context — reports `UNAVAILABLE`, and `register()` completes without subscribing.

`showNotification` uses `ServiceWorkerRegistration.showNotification` (the only path that works on Chrome for Android) and falls back to the `Notification` constructor; `cancelNotification` closes the notification with the matching tag. A browser that never registered the worker can still show a notification but cannot reliably close it, which is the platform limit rather than a library choice. A `pushsubscriptionchange` event resubscribes in the worker and reports the new endpoint so the app can upload it again.

## Firebase setup and reviewed versions

The module pins Firebase Android Messaging 26.0.2 (the version mapped by Firebase Android BoM 35.2.0) and Firebase Apple SDK 13.2.0. Versions and platform requirements were reviewed against official Firebase and Kotlin documentation on 2026-11-26. Firebase recommends the FID registration APIs for new targeting flows; the old FCM registration-token APIs are deprecated.

References:

- [Firebase Android setup and BoM](https://firebase.google.com/docs/android/setup)
- [FCM Android registration and receiving](https://firebase.google.com/docs/cloud-messaging/android/get-started), [Android receive callbacks](https://firebase.google.com/docs/cloud-messaging/android/receive-messages)
- [FCM Apple setup and FID registration](https://firebase.google.com/docs/cloud-messaging/ios/get-started), [Apple receive callbacks](https://firebase.google.com/docs/cloud-messaging/ios/receive-messages)
- [Firebase Apple platform requirements](https://firebase.google.com/docs/ios/setup)
- [Kotlin SwiftPM import](https://kotlinlang.org/docs/multiplatform/multiplatform-spm-import.html)
- [Apple notification service extension requirements](https://developer.apple.com/documentation/usernotifications/unnotificationserviceextension)
