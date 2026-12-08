# Analytics and crash reporting

`:weft-analytics` is the one place a Weft app records what happened: events, screens, the current
user, user properties, handled errors, and the marker a killed process leaves behind. This page is the
decision record for the contract, the consent machine, and what each platform can honestly promise.

## Why one capability instead of one module per provider

An app that records product analytics already has to answer four questions before it can send
anything: may I collect, what is this event called, is this value inside the provider's limit, and
what do I do when the provider fails. Those answers do not depend on the provider. Keeping them in the
capability means a provider adapter is a mapping and nothing else, and swapping a provider does not
re-implement consent.

`WeftAnalytics` installs under `AnalyticsPlugin`, so an app has one analytics at a time. Several
providers are reached by installing several adapters in one plugin (`CompositeAnalytics`), not by
installing several plugins — otherwise an app's graph would split per provider.

```kotlin
Weft {
    install(WeftAnalytics) {
        adapters = listOf(FirebaseAnalyticsAdapter(context))
        crashAdapters = listOf(FirebaseCrashlyticsAdapter())
        consent = WeftAnalyticsConsent.Unknown
    }
}
```

An app that drives its graph from contributions gets the platform's default adapters through
`WeftAnalyticsWeftContribution`, which is what `:weft-analytics` contributes to Koin.

## Consent

| From | Event | To | Side effect |
| --- | --- | --- | --- |
| (none) | `prepare` | `Buffering(0)` | Nothing delivered, nothing retained |
| `Buffering(n)` | `track`/`screen`/`identify` | `Buffering(n+1)` | Held in memory; the oldest is dropped past `bufferLimit` |
| `Buffering(n)` | `setConsent(Granted)` | `Ready`/`Degraded` | Replayed in order, then delivered live |
| `Buffering(n)` | `setConsent(Denied)` | `Off(ConsentDenied)` | Buffer discarded, adapters closed |
| `Ready` | `setConsent(Denied)` | `Off(ConsentDenied)` | Later calls dropped |
| any | `close()` | `Off(Closed)` | Adapters closed, later calls dropped |

The buffer is memory-only by decision: it can hold a user id or a screen parameter, so a process death
discards it instead of replaying it on the next launch. A build that wants no pre-consent retention
sets `bufferLimit = 0`.

## Provider limits

`WeftAnalyticsRules` applies the Google Analytics 4 collection limits once, before fan-out: 40
characters for an event or parameter name with an ASCII letter first, 25 parameters per event, 100
characters per string value (`page_title` 300, `page_referrer` 420, `page_location` 1000), 25 user
properties, 256 characters for a user id, and no control characters. The `firebase_`, `google_`, and
`ga_` prefixes and the automatically collected event names are refused outright.

Repairs are truncation and character removal; anything that cannot be repaired is dropped. Every
repair and drop is reported as `WeftAnalyticsIssue.RuleViolation` unless `strict = false`, and
`failFast = true` turns the same condition into an exception for tests and debug builds.

## What each platform promises

| | Android | iOS | Desktop | Web |
| --- | --- | --- | --- | --- |
| Events | `FirebaseAnalytics.logEvent` | `FirebaseAnalytics` through SwiftPM import | no sink (`Off(Unavailable)`) | `gtag('event', …)` bridge |
| Screens | `screen_view` with `firebase_screen` and `firebase_screen_class` | same | — | `page_view` with `page_title` |
| User | `setUserId`, `setUserProperty` | `setUserID`, `setUserPropertyString` | — | `gtag('set', …)` |
| Errors | Crashlytics `recordException`, `setCustomKey`, `log` | app-supplied `WeftCrashAdapter` | — | — |
| Previous-run crash | `SharedPreferences` marker | `NSUserDefaults` marker | temp-file marker | `localStorage` marker |

Desktop is the one platform with no analytics SDK in this milestone, and the module says so: the
Desktop adapter is a `NoSinkAnalyticsAdapter`, so the plugin reports `Off(Unavailable)` and counts what
it refused instead of pretending to send. An app that wants desktop telemetry installs its own
`WeftAnalyticsAdapter`.

Android needs an application context before the contribution can build the Firebase adapter; call
`initializeWeftAnalytics(context)` from the app's entry point, exactly as `initializeWeftAds` is
called. iOS builds the adapter only once `FirebaseApp` is configured, so an unconfigured app reports
`Off(NoAdapter)` instead of logging a Firebase error per event.

## Screen tracking without changing navigation

`WeftNavScreenTracker` reads `WeftNavController.currentRoute`, which is Compose state, through
`snapshotFlow`. `:weft-navigation` therefore does not know analytics exists, and a route can be kept
out of collection by returning `null` from the mapper. `WeftTrackScreen` covers a composition that is
not a navigation entry and adds a `weft_screen_end` event with the dwell time on exit.

## Crash reporting

A process cannot report its own death. `WeftCrashSentinel` writes a "session open" marker at start and
clears it on a clean exit; the next launch that finds the marker reports
`WeftAnalyticsErrorKind.PreviousRunCrash`. The module deliberately does not install
`Thread.setDefaultUncaughtExceptionHandler` or `NSSetUncaughtExceptionHandler`: that handler belongs to
the app, which may already have Crashlytics' handler, and taking it would silently disable the app's
own policy. An app that owns a handler calls `record` before it rethrows.

Without a `WeftCrashAdapter`, `record` becomes the `weft_non_fatal` event, so an error is never lost
just because a crash reporter is missing.

## Known limits

- Android reports that the chooser handed a share off, never that the target finished; the same is
  true of analytics delivery. Delivery is fire-and-forget by provider design.
- iOS ships no Crashlytics adapter in this milestone; the crash contract takes an app-supplied
  `WeftCrashAdapter`, which is how an app already using Crashlytics keeps its mapping upload.
- The Web adapter sends only what the page's `gtag` accepts; a page without the script reports
  `Off(Unavailable)`.
- Real-project validation — an actual Firebase project, a consent dialog, and a page with gtag — is a
  release gate, not a unit test.
