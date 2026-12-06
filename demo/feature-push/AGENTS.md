# feature-push - the push tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-push` module only.

## Role

This module proves that `weft-push` works without a push provider. The demo runtime installs
`LocalPush`, so the page can read the platform's notification authorization, ask for it, and post a
local notification from the app itself; no Google services file ships with the demo. The
Capabilities card reports what is installed, whether a provider registration exists (it does not,
for a local-only runtime), and that remote delivery is `FirebasePush`'s job.

The push leaves only read the platform state and present what they are given, so this module owns
the request: `PushPermission.kt` declares `rememberPushPermissionHandle`. Android asks for
`POST_NOTIFICATIONS` with an Activity result launcher on API 33 and newer and links to the app's
notification settings on Android 12 and older, where notifications are granted at install time. iOS
shows its own one-time prompt through `LocalPush.requestNotificationPermission()` and points at
Settings after a denial.

## Entry points

- `PushDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 62`.
- `PushDemoScreen` - capability status, the permission card, the local-notification card, and what
  remote delivery would need.
- `PushPermission` / `rememberPushPermissionHandle` - the `expect`/`actual` permission requester.
- `PushDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` and `run.thespot.weft:weft-push`; on Android it also uses `activity-compose`
for the permission launcher and `lifecycle-runtime-compose`. The app installs `LocalPush` in its
runtime and calls `WeftPushAndroid.initialize(context)` from the Android entry point, because the
platform notification service needs the application context and the demo configures no Firebase app.

## Rules

- Read the permission from `PushPlugin.permissionStatus()` after every change instead of trusting
  the dialog callback; a granted dialog can still leave delivery switched off in settings.
- Never catch `CancellationException`; a cancelled request is not a failure.
- Keep `LocalPush` in the demo runtime. Installing `FirebasePush` too would be a second `PushPlugin`,
  which the registry rejects, and the demo ships no Firebase configuration.
- Report the platform's typed `PushPermissionStatus` verbatim; do not invent labels such as "allowed
  by default" for a state the platform did not report.
- Keep the `@Preview`; a preview has no activity result registry, so it renders the not-installed
  state and the permission card's "cannot ask here" state.

## Verification

```sh
./gradlew -p demo :feature-push:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
