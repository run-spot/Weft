# Sharing and deep links

`:weft-share` puts the two directions of one boundary in one module: content leaving the app through
the system share sheet, and links coming in as navigation. They belong together because both bridge
the platform's own concept of "hand this to something else" — `Intent`, `NSURL`, `navigator` — and
both are the app's manifest and `Info.plist` declarations as much as they are code.

## Sharing

```kotlin
val sheet = rememberWeftShareSheet { result ->
    when (result) {
        is WeftShareResult.HandedOff, WeftShareResult.Completed -> Unit
        WeftShareResult.Cancelled -> Unit
        is WeftShareResult.CopiedToClipboard -> showSnack("Copied")
        is WeftShareResult.Unavailable -> showSnack("Sharing is not available here")
        is WeftShareResult.Failed -> report(result.failure)
    }
}
if (sheet.capability != WeftShareCapability.None) {
    Button(onClick = { sheet.share(WeftShareRequest(WeftShareContent.Link(url))) }) {
        Text(if (sheet.capability == WeftShareCapability.Sheet) "Share" else "Copy link")
    }
}
```

A share request carries one kind of content — text, a link, one file, or several files — because the
platform sheets take exactly one. The launcher is a composition-scoped object, not a view-model
dependency: Android registers an activity result for the chooser, iOS presents from a view controller,
and the Web must call `navigator.share` inside the user gesture the click provides.

| | Android | iOS | Desktop | Web |
|---|---|---|---|---|
| API | `ACTION_SEND` / `ACTION_SEND_MULTIPLE` + `Intent.createChooser` | `UIActivityViewController` | AWT clipboard | `navigator.share` |
| Outcome | `HandedOff(target)` | `Completed` / `Cancelled` | `CopiedToClipboard` | `Completed` / `Cancelled` |
| Files | `FileProvider` `${applicationId}.weft.share`, 1 MiB cap | temporary file URL | `Unavailable` | `File` from base64, 8 MiB cap |
| Excluded targets | ignored (a chooser excludes components, not kinds) | `excludedActivityTypes` | — | — |
| Capability | `Sheet` | `Sheet` | `ClipboardOnly` | `Sheet`, else `ClipboardOnly` |

Android cannot observe whether a chosen target actually sent the content, so its result is
`HandedOff` and a screen must not claim "sent" from it. iOS reports the real outcome through
`completionWithItemsHandler`. Desktop has no system share sheet at all; text and links reach the
clipboard and say so, and a file reports `Unavailable` because the clipboard cannot carry a readable
grant. The merged manifest contributes the share `FileProvider` with the authority
`${applicationId}.weft.share` inside `<application>`, the only place the manifest merger accepts a
component; a provider declared directly under `<manifest>` makes a consuming app's resource linking
fail with "unexpected element `<provider>` found in `<manifest>`". The class is `WeftShareFileProvider`
rather than `androidx.core.content.FileProvider` because the merger treats providers by class name: an
app that consumes this module and a second one that declares the androidx class with its own authority
fails with "Attribute provider#androidx.core.content.FileProvider@authorities ... is also present at".

## Deep links

A feature declares the links it answers beside the routes it already declares:

```kotlin
@Serializable data class RecordDetailRoute(val recordId: String) : NavKey

@Factory(binds = [WeftDeepLinkEntry::class])
class RecordsDeepLinkEntry : WeftDeepLinkEntry {
    override val deepLinks = listOf(
        weftDeepLink<RecordDetailRoute>(
            WeftLinkPattern(
                scheme = "weft",
                host = "record",
                path = listOf(WeftLinkSegment.Parameter("id", WeftLinkParameterType.Integer)),
            ),
        ) { parameters -> parameters.int("id")?.let { RecordDetailRoute(it.toString()) } },
        weftDeepLink<RecordDetailRoute>(
            WeftLinkPattern(
                scheme = "https",
                host = "weft.runthespot.com",
                path = listOf(
                    WeftLinkSegment.Literal("record"),
                    WeftLinkSegment.Parameter("id"),
                ),
            ),
        ) { parameters -> parameters.string("id")?.let(::RecordDetailRoute) },
    )
}
```

The app builds one resolver and one handler:

```kotlin
val config = WeftDeepLinkConfig(
    defaultScheme = "weft",
    httpsHosts = setOf("weft.runthespot.com"),
)
val resolver = remember(entries) { WeftDeepLinkResolver(entries, config) }
val handler = remember(resolver) {
    WeftDeepLinkHandler(resolver, controller, guards = listOf(AuthGuard(login)), config = config)
}
rememberWeftDeepLinkHandler(handler)
```

`WeftLink` keeps the scheme, host, port, decoded path segments, the query in order with repeated keys,
and the fragment, plus the raw text. `weft://record/42` (host `record`, path `[42]`) and
`weft:/record/42` (no host, path `[record, 42]`) are different shapes and two different patterns. Ports
that are the scheme's default normalize to `null`, so a universal link and a custom-scheme link can
share a pattern.

`WeftDeepLinkResolver` is deterministic: patterns rank by literal segment count, then path length, then
their text form, so the answer never depends on registration order. Two patterns that match the same
links are refused in the constructor, which fails the app at start-up instead of routing users at
random.

### The handler's state machine

| Input | Condition | State | Effect |
|---|---|---|---|
| `handle(raw)` | unparseable | `Dropped(MalformedLink)` | none |
| | no pattern | `Dropped(Unhandled)` | the app stays where it is |
| | guard `Block` | `Dropped(Blocked)` | none |
| | guard `Hold` | `Pending(GuardHeld)` | `resume()` continues the same link |
| | route already on top | `Dropped(AlreadyVisible)` | no duplicate push |
| | host not attached | `Pending(HostNotReady)` | the pump applies it when the host attaches |
| | ready | `Navigating` → `Handled` | `push`, or `replaceAll` for `ReplaceRoot` |
| | interceptor `Refuse` | `Dropped(Blocked)` | the stack does not move; the detail carries the interceptor's reason |
| | interceptor `Redirect` | `Navigating` → `Handled(redirect target)` | the interceptor's screen opens, so the link counts as handled |
| `resume()` | nothing pending | unchanged | idempotent |
| | pending | `Navigating` → `Handled` | guards re-evaluated |
| pump | host attaches within `hostReadyTimeoutMillis` | `Pending` → `Handled` | once per pending link |
| pump | timeout | stays `Pending` | kept, never dropped |

`WeftNavController` ignores calls made before its host attaches, so a link that arrives first is
`Pending(HostNotReady)`: the pump waits on the controller's `attached: StateFlow<Boolean>` (through
`awaitAttached(hostReadyTimeoutMillis)`) and opens the link the moment a host attaches. The attach
signal, not the stack depth, is what counts — a custom host can attach an empty stack and still take
the route — and a link that outlives the timeout stays pending instead of being dropped. That signal
comes from `weft-navigation`'s N1 (`backStack`, `attached`, `awaitAttached`), which is this
module's dependency floor. The last link wins, because a cold start can deliver a deep link and a push
notification moments apart and the later one is the user's actual intent.

The controller runs its interceptors on every request, so the handler asks for a result rather than
just issuing a call: `push`/`replaceAll` answer `Applied`, `Redirected`, `Refused`, or `NotApplied`,
read from the controller's `lastRefusal` for the request that just ran. A redirect still opens a
screen and is `Handled` on the interceptor's route; a refusal is `Dropped(Blocked)` with the
interceptor's stable reason in the detail (`interceptor_loop` when the redirect chain exceeded its
depth); `NotApplied` (no attached host) stays `Pending(HostNotReady)`. Every link is applied with
`WeftNavOrigin.DeepLink`, so an interceptor can tell a link from a tap. The floor for that is the
`weft-navigation` release that ships `WeftNavOrigin` and `lastRefusal` (N2).

### Platform intake

| | Entry point | The app owns |
|---|---|---|
| Android | `WeftDeepLinkAndroid.linkFromIntent(intent)` — `intent.data`, then the `weft.push.route` extra, then `weft.push.data`'s `link` key | a `VIEW` `intent-filter` (custom scheme, and `autoVerify` for the https host), `launchMode="singleTask"`, and `setIntent` in `onNewIntent` |
| iOS | `WeftDeepLinkIos.linkFrom(url:)`, `linkFrom(userActivity:)`, `linkFromPush(userInfo:)` | `CFBundleURLTypes`, `com.apple.developer.associated-domains`, and an `apple-app-site-association` file on the server |
| Desktop | `WeftDeepLinkDesktop.linkFrom(args)` | registering the scheme with the OS, and forwarding a second instance's arguments |
| Web | `WeftDeepLinkWeb.install()`, then `handle.next().collect { handler.handle(it) }` | server routing for a deep path, and the service worker's notification route |

### Push notifications

The bridge does not depend on `weft-push` and does not change it. `resolvePushRoute` accepts what a
backend already sends: an absolute link is parsed as written, a leading `/` is dropped, and a bare
token becomes `"$defaultScheme://$token"`. Without that rule every existing notification would parse
as a malformed link.

## Who owns what

The module owns the grammar, the matching, the state machine, the platform sheets, and the file
grant. The app owns the intent filters, the associated domains, the `apple-app-site-association` and
`assetlinks.json` files, the notification payload's route key, and the guards. Universal-link
verification needs an owned domain and a signing certificate, so it is a release gate rather than a
unit test.
