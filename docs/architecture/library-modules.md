# Weft Bridge Library Modules

The bridge-library workspace is a multi-project Gradle build inside the Weft repository. Each published capability is a separate Kotlin Multiplatform leaf with its own API and dependencies. `:weft-core` owns the plugin installation contract and provider-neutral map contracts. The BOM aligns library versions, and the coordinated release also includes the live-activity library and the published Gradle plugin.

## Initial modules

| Gradle path | Artifact ID | Responsibility | Current milestone |
| --- | --- | --- | --- |
| `:weft-core` | `weft-core` | Plugin container, map models, Compose `WeftMap` and content tree | M1: plugin and map contracts |
| `:weft-map` | none | Namespace parent for provider leaves | No tasks or publication |
| `:weft-map:kakaomap` | `weft-kakaomap` | Kakao Maps provider binding, Android/iOS adapters, and Desktop/Web placeholder surfaces | M1/M2: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; local fixture passes, CI/remote consumer pending |
| `:weft-map:navermap` | `weft-navermap` | Naver Maps provider binding, Android/iOS adapters (SDK 3.24.1), and Desktop/Web placeholder surfaces | M1/M2: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; local Android/iOS consumer gates pass, remote Maven consumer pending |
| `:weft-audio` | none | Namespace parent for audio-engine leaves | No tasks or publication |
| `:weft-audio:system` | `weft-audio-system` | System audio engine: `SoundPool` for one-shots and parameterised loops plus `MediaPlayer` for music and `AudioManager` focus on Android, `Unavailable` on iOS/Desktop/Web, and the packaged-asset convention | M1: contract, Android engine, common/JVM tests, and an `Unavailable` runtime on the other three targets; device audibility, focus, and background validation pending |
| `:weft-game` | none | Namespace parent for game-engine leaves | No tasks or publication |
| `:weft-game:unity` | `weft-game-unity` | Unity engine binding: reflective `UnityPlayer` adapter on Android, app-supplied `UnityFrameworkBridge` on iOS, WebGL build on a DOM canvas on Web, and the same build in the OS web view on Desktop | M1: implementation and local Android/JVM/iOS/Web compilation; exported-player and WebGL consumer validation pending |
| `:weft-game:bevy` | `weft-game-bevy` | Bevy engine binding: `SurfaceView` + `ANativeWindow` into the app-built `libweft_bevy_runtime.so` on Android, `Unsupported` on iOS/Desktop/Web, and `BevyRuntime` frame statistics beside the game contract | M1: implementation, common/JVM tests, and local Android build; S25 Ultra device run at 93.2 fps and a full Android consumer gate pending |
| `:weft-sensor:gps` | `weft-gps` | Provider-neutral GPS stream, native Android/iOS location adapters, Web `navigator.geolocation`, and Desktop `LOCATION_UNAVAILABLE` runtime | M1/M2: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; permissions and device/browser validation pending |
| `:weft-designsystem` | none | Namespace parent for design-system leaves | No tasks or publication |
| `:weft-designsystem:montage` | `weft-designsystem-montage` | Montage KMP implementation of `WeftDesignSystem` (default) | M1/M2: implementation added; Compose foundation fills the primitives Montage 0.0.13 does not publish. The iOS 26 glass bottom bar (P0) is in progress on a `WeftGlassKit` façade and falls back to the Compose bar on iOS 16 to 25 |
| `:weft-designsystem:material3` | `weft-designsystem-material3` | Compose Material 3 implementation of `WeftDesignSystem` | M1: implementation and iOS compile verified in CI |
| `:weft-designsystem:miuix` | `weft-designsystem-miuix` | MIUIX implementation of `WeftDesignSystem` | M1: implementation and iOS compile verified in CI |
| `:weft-login` | `weft-login` | Supabase OAuth PKCE, Android/iOS/Desktop/Web session storage, and Android Restore Credentials | M1/M2: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; provider and device validation pending |
| `:weft-push` | `weft-push` | FID-based registration, common message processing, and OS notification presentation on Android and iOS through Firebase Cloud Messaging; Desktop OS presenters with an optional SSE/WebSocket stream; Web Push through a service worker and `PushManager` | M2: Android presenter, iOS app/extension processor bridge, Desktop presenter and stream bridge, and Web subscription runtime |
| `:weft-bluetooth` | `weft-bluetooth` | BLE central scanning, GATT connection, and characteristic operations for Android and iOS, with Desktop/Web `UNSUPPORTED` runtimes | M1/M2: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; CI, permissions, and device validation pending |
| `:weft-navigation` | `weft-navigation` | Navigation 3 host, `WeftNavEntry` feature contract, route serializer registration, `WeftNavController` with back-stack publication, attach signal, and route interceptors, the back-stack result contract (`WeftNavResult`, `WeftNavResultRegistry`, `popWithResult`, `rememberWeftNavResult`), and default transitions | M1: module, demo, Android host test, and Apple compilation pass; CI pending |
| `:weft-webview` | `weft-webview` | Platform web view (Android `WebView`, iOS `WKWebView`, Desktop `WKWebView`/WebView2/WebKitGTK, browser frame), observable state, navigator, callbacks, and keyed view pooling | M1: common contract, four platform engines, and local JVM tests implemented; device and remote consumer validation pending |
| `:weft-billing` | `weft-billing` | `PurchaseManager` over Google Play Billing and StoreKit 2 (`WeftBillingKit`), hosted web checkout for Desktop and Web, Compose purchase button | M1: shared and platform adapters implemented; store-account and device purchase validation pending |
| `:weft-ads` | `weft-ads` | AdMob banner/interstitial/rewarded with a shared Compose contract, iOS GoogleMobileAds through SwiftPM import, a Desktop banner provider, and a Web AdSense/HTML slot provider | M1: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; local compilation, framework link, and unit tests pass, live fill pending |
| `:weft-media` | `weft-media` | System photo picker and camera with one resize and re-encode step: Android `PickVisualMedia`/`TakePicture` and `Bitmap`, iOS `PHPickerViewController`/`UIImagePickerController` and `UIImage`, Desktop ImageIO with `Unsupported` pickers on Desktop and Web | M1: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; local compilation, framework link, and unit tests pass, device pick and capture pending |
| `:weft-biometrics` | `weft-biometrics` | `BiometricPrompt` on Android and `LAContext` on iOS through `WeftBiometricsKit`, plus an Android Keystore `EncryptedPrefsSecureStore` and iOS Keychain store, with app-supplied Desktop storage and `Unsupported` Web runtimes | M0/M1: shared contract, Android and iOS adapters, and unit tests implemented; device prompt and Keychain round-trip validation pending |
| `:weft-share` | `weft-share` | System share sheet (Android chooser with `FileProvider` files, iOS `UIActivityViewController`, the Desktop clipboard, `navigator.share` on the Web) and the `URI -> NavKey` deep-link bridge (parser, patterns, guards, host-aware handler) | M0/M1: shared contract, Android, iOS, Desktop, and Web adapters, and unit tests implemented; device share and universal-link validation pending |
| `:weft-analytics` | `weft-analytics` | `AnalyticsPlugin` over Firebase Analytics and Crashlytics on Android, Firebase Analytics through SwiftPM import on iOS, a `gtag` bridge on the Web, and a no-sink Desktop adapter: event, screen, identity, and error contracts, the provider collection limits, the consent buffer, and the previous-run crash sentinel | M0/M1: shared contract, rules, consent machine, fan-out isolation, four platform adapters, and unit tests implemented; real-project and device validation pending |
| `:weft-live` | `weft-live` | Finite live-activity lifecycle with Android notifications, an ActivityKit/WidgetKit façade, and Desktop/Web `Unsupported` platforms | M1: Android, iOS, Desktop JVM, and Web (`wasmJs`) implemented; external Apple consumer and remote SwiftPM source pending |
| `:weft-bom` | `weft-bom` | Calendar-versioned Maven BOM aligning every published leaf and `weft-live` while its release gate is enabled | M0: build and publication skeleton |
| `:weft-gradle-plugin` | `weft-gradle-plugin` | Published Gradle plugin with id `run.thespot.weft.verify`; included in the coordinated release and excluded from the BOM | M1: plugin and health verification |

The workspace uses group `run.thespot.weft` and shared development version `0.1.0-SNAPSHOT`; the six original default artifacts and BOM were published at version `0.1.1`, and the current release is `0.12.0` for the libraries with `weft-bom:2026.12.16` as its calendar-versioned platform, and `:weft-rive` joins the coordinated set with `app.rive:rive-android` as its only added Android dependency. Bluetooth, `:weft-navigation`, `:weft-live`, and `:weft-gradle-plugin` join the coordinated release set. The GPS stream's permission flow and Android/iOS device behavior still need validation. Bluetooth BLE adapters are implemented, with Android/iOS CI compilation, permission flows, and device testing remaining open. Login implements the Supabase path; its project and device validation remain open, and a generic OIDC adapter for Spring-backed profiles is future work. Push has its public API and first Firebase adapters, but CI and a separate Android/iOS consumer must validate both platform paths. The Kakao provider still needs CI and a separate consumer to validate its Android/iOS path. The Naver provider's Android publication and iOS dynamic-framework consumer pass locally; runtime iOS tests require Apple Silicon, and CI plus a separate Maven consumer remain release gates. `:weft-live` is always included in root verification and now ships in the coordinated release and BOM with `weftLiveReleaseEnabled=true`; its remote SwiftPM source and external Apple consumer remain separate validation work.

## Login capability roadmap

The first `:weft-login` implementation targets Supabase Auth: OAuth 2.0 Authorization Code with PKCE, Keychain/Keystore session storage, and Android Restore Credentials through Supabase's experimental passkey endpoints. A PKCE-capable generic OIDC adapter remains future work for Spring-backed profiles. Keep provider transport inside the Weft artifact and app modules on the approved Weft/Ktor/Ktorfit allowlist. PKCE is a Weft sign-in policy and does not inherently require an application backend. See the [Supabase login guide](login.md) for setup and current release limitations.

## Plugin installation model

`:weft-core` owns the plugin registry and a container-neutral `WeftContribution` contract. Each
capability module can expose one contribution, while a multi-module app collects contributions and
builds one runtime. The app's Koin module is the single aggregation point:

~~~kotlin
@Module
@Configuration
class AppWeftModule {
    @Single
    fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)
}

@KoinApplication
class AppKoinApplication

startKoin<AppKoinApplication> {
    properties(
        mapOf(
            "weft.kakaoMap.nativeAppKey" to kakaoNativeAppKey,
            "weft.login.supabaseUrl" to supabaseUrl,
            "weft.login.publishableKey" to supabasePublishableKey,
            "weft.login.redirectUri" to loginRedirectUri,
        ),
    )
}
val weft = KoinPlatform.getKoin().get<Weft>()
~~~

Each implemented capability leaf publishes a Koin `@Configuration` module and a `@Single`
contribution. Koin's Compiler Plugin discovers configured modules from the app classpath, and the
app injects every `WeftContribution` into one factory. Kakao Maps reads its native app key from
`weft.kakaoMap.nativeAppKey`; Supabase login reads `weft.login.supabaseUrl`,
`weft.login.publishableKey`, and `weft.login.redirectUri`. These are public client settings; never
put a Supabase secret or service-role key in Koin properties. Firebase push uses
`DefaultPushMessageProcessor`, or receives an app-provided `PushMessageProcessor` definition.
`weft-live` contributes when the optional artifact is present, but the app must provide a
platform-specific `LiveActivityPlatform` definition. Each contribution performs the same
`WeftConfig.install` call that a direct consumer would write. A consumer that does not start Koin
can continue to build a runtime with `Weft { install(...) }`.

The `:weft-sensor:gps` contribution installs `Gps` under its own `GpsPlugin` type. GPS and maps can
therefore be installed in the same runtime; adding another sensor leaf gives that sensor a separate
plugin type and dependency.

The `:weft-bluetooth` contribution installs `Bluetooth` under its own `BluetoothPlugin` type. It
exposes BLE scanning and GATT access without requiring Koin; consumers can also install it directly
with `Weft { install(Bluetooth) }`.

The provider-side contribution stays with its implementation:

~~~kotlin
@Single
class KakaoMapWeftContribution(
    @Property("weft.kakaoMap.nativeAppKey") private val nativeAppKey: String,
) : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(KakaoMap) {
            this.nativeAppKey = this@KakaoMapWeftContribution.nativeAppKey
        }
    }
}

@Module
@ComponentScan
@Configuration
class KakaoMapKoinModule
~~~

Every contribution class above is keyed by its own type, so a graph can hold several of them. An
app that writes its own definitions must do the same: return the concrete contribution type and add
the interface with `@Single(binds = [WeftContribution::class])`. Two `@Single` definitions that both
return `WeftContribution` without a qualifier collide in Koin's registry, the later one overwrites
the earlier one, and the app fails at first use with `MissingWeftPluginException` even though Koin's
compile-time graph check passes. A contribution bound only under its own type is also invisible to
`getAll<WeftContribution>()`. `verifyWeftPlugins` rejects both mistakes and resolves
`weft.get(XPlugin::class)` against the contribution artifacts listed in its capability registry.

The Koin Compiler Plugin generates module DSL code that uses `koin-core`. Each capability leaf
with annotated modules declares `koin-core` as an implementation dependency and exposes
`koin-annotations` to consumers; the Kakao leaf follows that contract. An app module that declares
`AppWeftModule` and `AppKoinApplication` applies the compiler plugin and declares `koin-core` plus
`koin-annotations` in `commonMain`:

~~~kotlin
plugins {
    id("io.insert-koin.compiler.plugin") version "1.2.1"
}

kotlin {
    sourceSets.commonMain.dependencies {
        implementation("io.insert-koin:koin-core:4.2.2")
        implementation("io.insert-koin:koin-annotations:4.2.2")
    }
}
~~~

As reviewed on 2026-12-08, Koin's official setup lists Koin 4.2.2 with the Compiler Plugin as a
separate version; the older KSP processor is deprecated and the plugin supports K2 from Kotlin
2.3.20. Compiler Plugin 1.2.4 and earlier break on Kotlin 2.5.0 — a `@Module` class crashes the
compiler with `NoSuchMethodError: IrUtilsKt.hasDefaultValue`, `create(::fn)` definitions fail at
runtime with "Koin Compiler plugin is missing", and `singleOf`/`factoryOf`/`scopedOf`/`viewModelOf`
definitions were invisible to compile safety — so Weft pins Compiler Plugin 1.3.0-Beta1, whose
compatibility list names Kotlin 2.5.0 and verifies 2.4.21. That plugin is a beta: keep the version
pinned exactly and revisit it when 1.3.0 ships stable. Automatic discovery from a separately published KMP artifact is also a consumer-validation
gate. See [Koin Compiler Plugin setup](https://insert-koin.io/docs/setup/compiler-plugin/),
[Koin multi-module apps](https://insert-koin.io/docs/reference/koin-android/multi-module/), and
[Koin releases](https://insert-koin.io/docs/support/releases/).

Each plugin declares the `KClass` it installs under, and a capability family publishes one interface that its implementations use. `KakaoMap` and `NaverMap` install as `MapPlugin`; an app chooses one provider per `Weft` runtime. `WeftMap` resolves that contract from `LocalWeft` and invokes its `MapContentRenderer` function value to publish immutable camera, marker, polyline, polygon, and circle snapshots to the platform adapter. Kakao Android and iOS also implement camera commands, camera snapshots, map and marker callbacks, and marker presentation options. Naver currently retains its existing camera and marker behavior. Keeping the Compose renderer in a function value avoids abstract composable-member dispatch in Kotlin/Native. `Gps` installs as `GpsPlugin`, a distinct slot that can coexist with a map and other sensor capabilities. A future map provider can implement the same interface without changing map UI code.

Because the plugin type identifies the slot, only one plugin per type may be installed; a second installation throws `DuplicateWeftPluginException` naming the type and both plugin names. Resolution through `get<T>()` (or `get(KClass)`) throws `MissingWeftPluginException` when no plugin is installed, while `getOrNull<T>()` returns `null` for optional capabilities. Plugin `install` hooks run once after every registration is prepared, so a plugin may resolve peer plugins from the completed `Weft` scope.

`:weft-core` holds no Koin, vendor, or platform types. Provider modules add their plugin types, configuration, Koin contribution, and adapters on top of it and keep Android and Apple SDK types in their platform source sets.

## Compose entry point

`:weft-core` also owns the one place a composition receives the runtime: `LocalWeft` (a `staticCompositionLocalOf` whose read fails with an explanatory message when nothing provides it) and `WeftApp(weft) { ... }`, which provides it. The map DSL and `WeftMap` require Compose Runtime, UI, and Foundation, exposed as API dependencies; this does not introduce a Material dependency.

Because the composition local is public API, the Compose runtime is an `api` dependency: an app that imports `LocalWeft` gets the same runtime it already uses for its screens.

## Health checks

Each capability library knows which endpoint accepts its credential, so the endpoint description lives with the plugin, not in a generic checker. `WeftHealthCheck` carries a name, a URL, headers, and a method; `WeftPlugin.healthCheck(plugin)` reports the probes for a prepared plugin; `Weft.healthChecks()` collects them in installation order and performs no I/O.

~~~kotlin
override fun healthCheck(plugin: SupabasePlugin): List<WeftHealthCheck> = listOf(
    WeftHealthCheck(
        name = "supabase-auth",
        url = "${plugin.config.url}/auth/v1/health",
        headers = mapOf("apikey" to plugin.config.anonKey),
    ),
)
~~~

`:weft-gradle-plugin` aggregates those probes with the endpoints a build configures and runs them in one `verifyWeftHealth` pass; its offline `verifyWeftPlugins` task runs inside `check` and also rejects credentials that must never reach a client build (a Supabase `service_role` JWT, a provider secret token, or a privileged property such as `serviceRoleKey`), reporting only `file:line` and the category so the value is never printed. Both are described in [`weft-gradle-plugin/AGENTS.md`](../../weft-gradle-plugin/AGENTS.md).

## Dependency allowlist verification

The direct-dependency policy in [Application dependency policy](dependency-policy.md) is enforced for Gradle builds by the same plugin. `verifyWeftDependencies` compares every external module a module declares against `allowedDependencyGroups` and `allowedDependencies`, with defaults for Weft, Ktorfit, Kotlin, Compose, Kotlinx, Ktor, Koin, AndroidX, and Google groups. It rejects direct underlying design-system dependencies (`run.thespot.montage`, Compose Material/Material3, MIUIX), fails a module that declares more than one `:weft-designsystem:*` leaf, and requires one design system when Compose UI-layer coordinates are declared; `requireDesignSystemForComposeUi` defaults to true and can be disabled only for a legitimate UI-foundation library without app tokens. Generic plugin consumers opt in with `weft { enforceDependencyWhitelist = true }`; Weft app convention plugins enable it by default so it runs with `check`. The task inspects declared external modules and project dependencies; file dependencies are skipped, test source sets are outside the allowlist, and an approved library may bring any transitive dependency its API needs.

## Source ownership

Each module uses the standard KMP source-set boundaries:

~~~text
  <published-leaf>/
  src/commonMain/kotlin/      # public API and platform-neutral models
  src/commonTest/kotlin/      # shared API behavior checks
  src/androidMain/kotlin/     # Android SDK adapter
  src/androidHostTest/kotlin/ # Android host-side checks when needed
  src/iosMain/kotlin/         # Kotlin/Native adapter and Apple interop
  src/jvmMain/kotlin/         # Desktop implementation in desktop/web-enabled modules
  src/wasmJsMain/kotlin/      # Browser/Wasm implementation in desktop/web-enabled modules
~~~

Only create a source-set implementation when a module milestone needs it. Keep Android and Apple SDK dependencies in their platform source sets. The `:weft-map`, `:weft-sensor`, `:weft-game`, `:weft-audio`, and `:weft-designsystem` parents are namespaces; `:weft-map:kakaomap`, `:weft-map:navermap`, `:weft-sensor:gps`, `:weft-game:unity`, `:weft-game:bevy`, `:weft-audio:system`, `:weft-designsystem:montage`, `:weft-designsystem:material3`, and `:weft-designsystem:miuix` are published leaves. The BOM is metadata-only and constrains `weft-core`, `weft-kakaomap`, `weft-navermap`, `weft-designsystem-montage`, `weft-designsystem-material3`, `weft-designsystem-miuix`, `weft-gps`, `weft-game-unity`, `weft-game-bevy`, `weft-audio-system`, `weft-login`, `weft-push`, `weft-bluetooth`, `weft-navigation`, `weft-webview`, `weft-billing`, `weft-ads`, `weft-media`, `weft-biometrics`, `weft-share`, and `weft-analytics` to the shared release version; it does not add runtime dependencies. When the explicit release gate is enabled, it also constrains `weft-live`. `:weft-core` owns the provider-neutral map, design-system, game, and audio contracts; sensor, design-system, game, and audio leaves own their adapters.

`:weft-push` owns the provider-neutral registration ID, message-processing contract, notification request, presenter API, and permission status. The sending backend constructs the FCM data payload; Android and iOS adapters present common processor results. Desktop and Web reuse `PushPayloadCodec` to read the same JSON envelope the app server sends, so one processor governs every platform. Its FCM setup, OS lifecycle boundaries, Desktop stream, and Web Push contract are described in [Push notifications](push-notifications.md).

## Platform targets

The common convention declares Android, iOS device (`iosArm64`), and Apple Silicon simulator (`iosSimulatorArm64`) targets. The Phase 1 modules (`:weft-core`, `:weft-navigation`, and the three `:weft-designsystem:*` leaves), the Phase 2 capability leaves (`:weft-login`, `:weft-push`, and `:weft-live`), and the Phase 3 capability leaves (`:weft-map:kakaomap`, `:weft-map:navermap`, `:weft-sensor:gps`, `:weft-bluetooth`, `:weft-webview`, `:weft-billing`, `:weft-ads`, `:weft-media`, `:weft-biometrics`, `:weft-share`, and `:weft-analytics`) additionally apply `weft.kmp-desktop`, which declares `jvm` for Desktop with JVM 17 and `wasmJs` for a browser-consumable Wasm target. The Wasm target intentionally omits a browser test environment: it would make the Kotlin plugin inject Node.js and Yarn repositories into the root project, which the settings-level `FAIL_ON_PROJECT_REPOS` policy rejects. Native map SDKs and BLE hardware adapters remain Android/iOS only while Desktop and Web keep shared composition roots compiling with explicit unsupported placeholders or runtimes (and browser geolocation on Web for `:weft-sensor:gps`). Android uses compile SDK 37, min SDK 24, and JVM bytecode target 17; Compose 1.12 requires API 37. Kakao and Naver Maps support iOS 13.0; the provider frameworks explicitly lower Kotlin 2.4's default iOS 15 minimum to 13.0. The NMapsMap 3.24.1 vendor binary advertises iOS 9.0, while the Naver Weft framework and consumer app retain iOS 13.0. `:weft-live` raises its Apple deployment floor to iOS 16.1 because ActivityKit Live Activities are unavailable before that release. These are leaf-specific targets, not a minimum OS promise for every Weft artifact. The Intel simulator (`iosX64`) target is intentionally absent: Compose Multiplatform stopped publishing `iosX64` artifacts (the last published version is `1.11.0-alpha01`), so a library that depends on the Compose runtime, `:weft-core` included, cannot resolve that target.

The official Kotlin compatibility guide lists Kotlin 2.5.0 with Gradle 8.14–9.8.1, AGP 8.8.2–9.4.1, and Xcode 27.0. The repository pins Gradle 9.7.0 and AGP 9.3.1, inside that range, while its Apple hosts stay on Xcode 26.3. Recheck the guide before changing the tuple, and record CI results separately from official compatibility ranges.

### Desktop and Web behaviour of the capability leaves

- **`:weft-login`:** Desktop (`jvmMain`) provides `JvmLoginStorage`, which persists entries as JSON in an owner-only file under `${user.home}/.weft/login` (`rwx------` directory, `rw-------` file on POSIX filesystems) using atomic replacement. Web (`wasmJsMain`) provides `WasmLoginStorage`, which stores plain strings in `window.localStorage` partitioned by a SHA-256 hash of the namespace. Neither Desktop nor Web manages separate key material: full-disk encryption (FileVault/BitLocker) is the at-rest boundary on Desktop, and cross-site scripting (XSS) is the effective boundary on Web. HTTP transport uses OkHttp (`ktor-client-okhttp`) on Desktop and Ktor's `Js` engine (`ktor-client-js`) on Web; SHA-256 runs from one pure-Kotlin implementation in `commonMain`, and Android Restore Credentials remain Android-only.
- **`:weft-push`:** Desktop (`jvmMain`) presents through the host OS (`osascript` on macOS, a PowerShell toast on Windows, `notify-send` on Linux) and reports `GRANTED` once that presenter answers, or `UNAVAILABLE` on a headless or unsupported host where presentation stays a no-op; when `DesktopPushConfig.streamUrl` is set, `register()` reads a Server-Sent Events or WebSocket stream in the background, runs `PushMessageProcessor`, emits on `notifications`, and presents `Display` results, while `registrationId` stays `null` because no provider assigns an installation id. Web (`wasmJsMain`) maps `Notification.permission` (`GRANTED`/`DENIED`/`NOT_DETERMINED`, `UNAVAILABLE` without the browser APIs), registers the app-served service worker and a `PushManager` subscription with the configured VAPID key, reports the endpoint as `registrationId`, and leaves the worker's notification display and cold-start `?weft.push.route=` handoff to the worker plus `FirebasePush.webPushClicks`/`webPushLaunchRoute`.
- **`:weft-game:unity`:** Desktop (`jvmMain`) and Web (`wasmJsMain`) host the game's Unity WebGL
  export. Web mounts the build on a DOM `<canvas>` placed over the game surface and polls the runtime
  queue; Desktop loads a generated page - or the app's `web.hostingUrl` - into the operating system's
  web view from `:weft-webview` and adopts the instance the page started. Both feed
  `ready`/`loading`/`error`/`message` records into the same controller state machine the native
  bridges use. A surface whose `UnityGameConfig.web` names no build reports
  `WeftGameState.Unsupported` with the missing property and renders the placeholder. Android reaches
  the `UnityPlayer` class from the app's exported `unityLibrary` AAR through reflection; iOS hosts the
  `UIView` an app-supplied `UnityFrameworkBridge` returns. The artifact links no engine binary and
  ships no WebGL build. See [Game engines](games.md).
- **`:weft-game:bevy`:** Android is the only target with a runtime, so Desktop (`jvmMain`), Web
  (`wasmJsMain`), and iOS report `WeftGameState.Unsupported` with the reason that the leaf drives an
  Android `SurfaceView` and an `ANativeWindow` and ships no runtime for them. See
  [Game engines](games.md).
- **`:weft-audio:system`:** Android is the only target with a runtime, so iOS (`iosMain`), Desktop
  (`jvmMain`), and Web (`wasmJsMain`) report `WeftAudioState.Unavailable` with the platform name and
  fail every cue with `WeftAudioPlaybackState.Failed`, which keeps a shared composition root building
  and playing nothing rather than shipping a silent stub that claims to work. See [Audio](audio.md).
- **`:weft-live`:** Desktop (`jvmMain`) provides `DesktopLiveActivityPlatform` and Web (`wasmJsMain`) provides `WebLiveActivityPlatform` for apps to inject into `WeftLive`. Both report `LiveActivityAvailability.Unsupported`, and `start`, `update`, and `end` throw `LiveActivityException(LiveActivityFailureReason.Unsupported, ...)` instead of silently dropping progress updates.
- **`:weft-map:kakaomap`:** Desktop (`jvmMain`) and Web (`wasmJsMain`) render an unsupported Compose placeholder surface and report `KakaoMapException` once through `onError`. Neither loads a vendor SDK, invokes map readiness callbacks, or renders overlay children; native Kakao Maps rendering remains Android and iOS only.
- **`:weft-map:navermap`:** Desktop (`jvmMain`) and Web (`wasmJsMain`) render an unsupported Compose placeholder surface and report `NaverMapException` once through `onError`. Neither loads a vendor SDK or renders overlay children; native NAVER Maps rendering remains Android and iOS only.
- **`:weft-sensor:gps`:** Desktop (`jvmMain`) fails collection of `locationUpdates` immediately with `GpsException(GpsFailureReason.LOCATION_UNAVAILABLE, ...)` because Desktop JVM has no standard OS location service. Web (`wasmJsMain`) backs `locationUpdates` with `navigator.geolocation.watchPosition` polled every 250 ms from a JS-side session registry, requires a secure context (`https` or `localhost`), applies `distanceFilterMeters` client-side with a shared haversine distance helper, and calls `clearWatch` on cancellation.
- **`:weft-bluetooth`:** Desktop (`jvmMain`) and Web (`wasmJsMain`) report `BluetoothAdapterState.UNSUPPORTED` and fail `scan()` and `connect()` with `BluetoothException(BluetoothFailureReason.OPERATION_NOT_SUPPORTED, ...)`. No Desktop BLE adapter ships in this module, and Web Bluetooth requires a Chromium secure context and a user-gesture `navigator.bluetooth.requestDevice()` call, so `weft-bluetooth` does not start scans from a background flow.
- **`:weft-webview`:** Desktop (`jvmMain`) hosts the operating system's own web view — `WKWebView` on
  macOS, WebView2 on Windows, and WebKitGTK on Linux — through JNA, inside a `SwingPanel`; it ships no
  browser. Web (`wasmJsMain`) renders the page in a sandboxed frame. A host with no engine draws the
  reason instead of a page. See [WebView](webview.md).

The commerce, capture, security, sharing, and analytics leaves state their Desktop and Web
behaviour in their own pages: [billing](billing.md) opens a hosted web checkout, [ads](ads.md) takes
an app-supplied Desktop banner and a Web AdSense slot, [media](media.md) keeps a working ImageIO
processor beside `Unsupported` pickers and cameras, [biometrics](biometrics.md) takes an
app-supplied Desktop store and refuses Web reads and writes, [share](share.md) uses the AWT
clipboard and `navigator.share`, and [analytics](analytics.md) reports a no-sink Desktop adapter and
a `gtag` Web bridge.

## Distribution boundary

The Kakao iOS adapter imports KakaoMapsSDK-SPM 2.12.19 through the Kotlin SwiftPM integration and packages the dependency lock/resource handling with the leaf. The Naver iOS adapter imports the official `SPM-NMapsMap` 3.24.1 package through the same integration; its dynamic NMapsMap/NMapsGeometry frameworks and `Assets.car` resource pass a local Xcode consumer build. The integration is Alpha; local framework linking and an Xcode simulator consumer have been validated, but runtime simulator tests require Apple Silicon and a remote Maven consumer remains a release gate. Maven Central publishes the KMP Gradle artifact, not a standalone XCFramework for native Swift consumers.

The live-activity candidate imports the `weft-live/iosInterop/WeftLiveKit` package. It exposes an Objective-C-compatible ActivityKit bridge and reusable WidgetKit/SwiftUI layouts to `iosMain`; the consuming app still owns the `NSSupportsLiveActivities` Info.plist entry, WidgetBundle registration, deep-link routing, and linking the same package into its app and widget extension. In-repository builds use the checked-in package directly, and release builds declare `https://github.com/run-spot/Weft.git` at their own release tag, so the published `swiftpm-metadata.json` carries a remote source instead of an absolute build-machine path. The root `Package.swift` is the thin catalog that exposes the module's Swift targets to that remote resolution; `weft-live` is included in the current BOM and coordinated release through the enabled release gate.

## References

- [Kotlin Multiplatform compatibility guide](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)
- [Android KMP library plugin](https://developer.android.com/kotlin/multiplatform/plugin)
- [KMP publication setup](https://kotlinlang.org/docs/multiplatform/multiplatform-publish-lib-setup.html)
