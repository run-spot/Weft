# Weft

**Weft is an agent-first Kotlin Multiplatform (KMP) and Compose Multiplatform (CMP) app toolkit — designed to be read, scaffolded, and verified by AI coding agents (Claude Code, Codex, Antigravity/Gemini, and the rest), not wired by hand.**

A person picks a project shape, a design system, and the platforms. An agent reads the harness, generates the module tree, and keeps the build honest. Everything in this repository exists to shorten that loop and make it checkable without a human in the middle:

- **Architecture docs** are the source of truth, so an agent can decide from written rules instead of guessing at conventions.
- **Skills** route an agent through those docs for one job at a time — scaffold, architect, UI, design spec, review, Apple bridge, game engine, Rive animation, app icon.
- **A scaffold CLI** turns a profile into a reviewable directory skeleton with a recorded decision file (`WEFT.md`).
- **Offline Gradle verification** fails the build when an agent drifts: uninstalled plugin lookups, leaked credentials, missing previews, a second design system, a hand-written Koin graph, a missing module landmark.

A human who wants the same thing gets it too: the CLI and the docs do not depend on any particular agent.

- **Humans** → [Quick start](#quick-start) · [Documentation](#documentation)
- **Agents** → [For Agents](#for-agents) — start there; it is the entry point this repository is written for.

## What the harness guarantees

Weft apps are the same shape by construction. Every profile requires Ktor Client + Ktorfit + Kotlin Serialization, Koin Annotations (Koin Compiler Plugin) as the composition root, exactly one Weft design system, Navigation 3 through `:weft-navigation`, a multi-project Gradle build with an included `build-logic`, and top-level `core/<capability>` / `feature/<capability>` modules with no `shared/` wrapper.

The verifier is what makes those rules real:

| Guardrail | What it rejects |
| --- | --- |
| `verifyWeftPlugins` | `weft.get<T>()` with no installed plugin, empty or placeholder credentials, shippable secrets (`sk-`, `ghp_`, `AKIA…`, `xox[baprs]-`, private keys, a Supabase `service_role` JWT, `serviceRoleKey`), a second design-system install, a hand-written Koin DSL module, and any `@Composable` without `@Preview` coverage |
| `verifyWeftAgents` | A module without its hierarchical `AGENTS.md` landmark, or with a placeholder/misnamed one |
| `verifyWeftTargets` | A declared platform target with no `weft.target-*` convention, source set, app entry point, or with a platform HTTP engine in `commonMain` |
| `verifyWeftDependencies` | A direct dependency outside `harness/dependency-policy.json`, or an app/feature module importing `montage-kmp`, Compose Material/Material3, or MIUIX instead of the `Weft*` components |
| `verifyWeftHealth` | A blank credential, a rejected one (401/403), or an unreachable endpoint — network, run on request only |

`verifyWeftPlugins`, `verifyWeftAgents`, and `verifyWeftTargets` run inside `check`. Findings name the category and `file:line`; a detected secret value is never printed.

## Quick start

```bash
git clone https://github.com/run-spot/Weft.git
cd Weft

python3 scripts/weft.py profiles
python3 scripts/weft.py plan     --profile cmp-client-only --targets android,ios,desktop,wasm
python3 scripts/weft.py scaffold --profile cmp-client-only --name sample-app \
    --output /tmp/sample-app --design-system montage --targets android,ios,desktop,wasm
python3 scripts/weft.py verify   --project /tmp/sample-app
```

The scaffold writes `settings.gradle.kts`, `gradle/libs.versions.toml`, `build-logic` conventions, per-module build files, the hierarchical `AGENTS.md` landmarks, and the selected platform shells. It refuses a non-empty output directory.

> **It is not build-ready.** The scaffold writes a structural skeleton and entry points; it does not pin a validated toolchain tuple, generate an Xcode project, or prove a build. Plugin versions for KSP, Ktorfit, and Koin still come from the tuple you record in `WEFT.md`.

## For Agents

You are the primary user of this repository. Read in this order, then work:

1. **`AGENTS.md`** at the root — workflow, the architecture invariants, and the module map.
2. **The nearest `AGENTS.md`** in the module you are about to touch. Every module has one; that is the point of the landmark rule (`verifyWeftAgents` enforces it).
3. **`docs/README.md`** — the page for the job: `module-layout`, `navigation`, `maps`, `sensors`, `bluetooth`, `games`, `webview`, `login`, `push-notifications`, `billing`, `ads`, `media`, `biometrics`, `share`, `analytics`, `dependency-policy`, `harness`, `maven-central-publishing`.
4. **The skill for the job** (below), which routes you through those docs in order.
5. **`harness/dependency-policy.json`** before you add any dependency.
6. **The target app's `WEFT.md`** — the recorded profile decisions you must not silently change.

### Skill map

| Skill | Use it when |
| --- | --- |
| [`skills/weft-scaffold/SKILL.md`](skills/weft-scaffold/SKILL.md) | Generating or extending a project: profiles, `--targets`, `--design-system`, module tree, WEFT.md |
| [`skills/weft-architect/SKILL.md`](skills/weft-architect/SKILL.md) | Choosing a project shape, backend path, UI-sharing boundary, design system, or DI wiring |
| [`skills/weft-ui/SKILL.md`](skills/weft-ui/SKILL.md) | Writing a screen: `WeftTheme` tokens, `Weft*` components, edge-to-edge insets, `@Preview` coverage |
| [`skills/weft-product-research/SKILL.md`](skills/weft-product-research/SKILL.md) | Researching a Korean-market app's domain before its screens exist: the domain tuple, the statutes and regulator guidance that apply with their enforcement dates, a graded evidence log, competitor store/review/terms benchmarking, and an obligation register mapped onto named screen sections; it hands the section map to `weft-korean-ui` rather than choosing components |
| [`skills/weft-korean-ui/SKILL.md`](skills/weft-korean-ui/SKILL.md) | Structuring a Korean-market app before writing screens: home archetype, CTA and overlay choice, form and list/state conventions, and Korean text and number rendering (particles, `tnum` amounts, links); it links the house rules in `weft-ui` and `weft-design-spec` rather than repeating them |
| [`skills/weft-design-spec/SKILL.md`](skills/weft-design-spec/SKILL.md) | Authoring the app's `DESIGN.md` before screens: Google's DESIGN.md format mapped to `WeftTheme` tokens and `Weft*` components |
| [`skills/weft-review/SKILL.md`](skills/weft-review/SKILL.md) | Auditing a project against its profile: module boundaries, DI graph, navigation, Swift usage, dependencies |
| [`skills/weft-apple-bridge/SKILL.md`](skills/weft-apple-bridge/SKILL.md) | Designing a Kotlin ↔ Apple SDK boundary: SwiftPM import, Objective-C façade, XCFramework distribution |
| [`skills/weft-game/SKILL.md`](skills/weft-game/SKILL.md) | Embedding a game engine: `UnityGame` via Unity as a Library on Android and `UnityFramework` on iOS, ProGuard/ABI rules, bridge protocol, Compose HUD |
| [`skills/weft-game-bevy/SKILL.md`](skills/weft-game-bevy/SKILL.md) | Running a Bevy (Rust) game in a Compose screen: `BevyGame`, the `libweft_bevy_runtime.so` build and packaging, the `SurfaceView`/`ANativeWindow` JNI surface, `BevyRuntime` frame stats, and the `BevyNativeCallback` R8 keep |
| [`skills/weft-icon/SKILL.md`](skills/weft-icon/SKILL.md) | Giving an app its identity: Android adaptive layers, iOS `AppIcon.appiconset`, and Desktop/Web icons from the zero-AI `iconkit-cli`, placed in the app shells |
| [`skills/assetkit/SKILL.md`](skills/assetkit/SKILL.md) | Getting real CC0 3D, 2D, FX, and audio assets with the zero-AI `assetkit` CLI, inspecting a model before binding, and placing the files in the app shells |
| [`skills/weft-r8/SKILL.md`](skills/weft-r8/SKILL.md) | Shipping a release build: R8 obfuscation, DEX and resource shrinking, app keeps versus library consumer keeps, `keep.xml`, `mapping.txt`, and the device pass that proves it |
| [`skills/weft-performance/SKILL.md`](skills/weft-performance/SKILL.md) | Keeping the UI smooth: `WeftFrameBudget` staged initialization, `WeftScreenState` loading/empty/error, the state components each leaf draws, and `WeftPerfReport` worst-frame and long-task capture |
| [`skills/weft-rive/SKILL.md`](skills/weft-rive/SKILL.md) | Showing a Rive animation: `WeftRiveSource.Bytes`, the data-binding writes and `numberFlow`, fit/alignment/touch, the overlay slot, and the per-target routes to `rive-android`, the `WeftRiveKit` façade, and the `@rive-app/canvas` DOM canvas |

The [Weft App Builder plugin](plugins/weft-app-builder) packages one app-builder skill and its required-stack reference for Codex, Claude Code, and Gemini CLI. The fifteen focused skills above remain available in the repository. A screen that shows a web page reads [WebView](docs/architecture/webview.md) and keeps the `weft-ui` screen rules: `rememberWeftWebViewState`, a `WeftWebView`, and a `@Preview` for the screen.

### Ready-to-use prompts

Copy one into Claude Code, Codex, or Antigravity/Gemini from a Weft checkout. They are written to be self-contained: each names the files to read and the verification to run before reporting.

**New app, four targets, Montage:**

```text
Read AGENTS.md, then skills/weft-scaffold/SKILL.md and skills/weft-architect/SKILL.md.
Scaffold a new Weft app named drive-log with profile cmp-client-only, design system montage,
and targets android,ios,desktop,wasm. Run python3 scripts/weft.py verify --project <path>.
Then implement the build skeleton, start the app on all four targets, and report anything you
could not resolve instead of calling it build-ready.
```

**Add a feature module with Navigation 3 and Koin Annotations:**

```text
Use skills/weft-architect and skills/weft-scaffold. Add a feature/settings module to this Weft app:
a @Serializable NavKey route, a @Factory(binds = [WeftNavEntry::class]) WeftNavEntry, screens built
from Weft* components, and no edits to the nav host beyond the @ComponentScan list. The presentation
module must collect koin.getAll<WeftNavEntry>() and render WeftNavHost. Run ./gradlew check.
```

**Author the app's design spec before writing screens:**

```text
Use skills/weft-design-spec. Copy references/DESIGN.template.md to DESIGN.md at the app root
and fill in Overview, Colors, Typography, Layout, Elevation & Depth, Shapes, Components, and
Do's and Don'ts against the design system recorded in WEFT.md. Lint it with
npx --yes @google/design.md lint DESIGN.md, fix any errors and explain any remaining warnings,
and make every screen follow it through LocalWeftTheme tokens rather than literals.
```

**Research a new app's domain before anyone draws a screen:**

```text
Use skills/weft-product-research. For this app idea, give me the research brief: the six frame
fields, the domain tuple with the statutes and articles that apply and the date you read each,
the obligation register with evidence grades, and the section map in flow order with each
section's escape hatch. Benchmark two direct competitors, two adjacent products, two leaders,
and two anti-patterns, and tell me what you rejected and why. List what you could not verify
and what would settle it. Then hand the section map to skills/weft-korean-ui for the screen
prescription; do not choose components in the research step.
```

**Structure a Korean-market screen before writing it:**

```text
Use skills/weft-korean-ui, then skills/weft-ui. For this app idea, give me the ten-section
prescription: the entry decision, one home archetype (A-F) with its reason, the navigation frame,
the screen inventory with each screen's top bar, primary action and three states, and the Weft
component stack. For the first run, give me each step with its required_conds, skip_conds, and (where
it asks for a permission) its JIT_perm_coachmark_timing. Then list which Weft gaps the screens hit
and whether we compose them or propose a :weft-core addition. Keep one design system, no provider
imports, and a @Preview per screen.
```

**Add a screen that follows the design system:**

```text
Use skills/weft-ui. Add a settings screen using WeftScaffold, WeftTopBar, WeftText, and WeftButton,
reading colours, spacing, shapes, and typography from LocalWeftTheme only — no literal colours,
no androidx.compose.material or montage imports. Handle insets with WeftScaffold's safeDrawing
defaults. Give every composable a @Preview with deterministic state. Run ./gradlew verifyWeftDependencies
verifyWeftPlugins.
```

**Add a map screen with camera and markers:**

```text
Use skills/weft-ui and docs/architecture/maps.md. Add a screen with WeftMap and
rememberWeftMapState(CameraPosition(LatLng(...), zoom = 15f)), one Marker, a Polyline, and a
follow-location effect that calls mapState.animateCamera on each GPS update from weft-gps. Keep the
content provider-neutral — no KakaoMap or NaverMap types in the screen. Add a @Preview with a fixed
camera and sample markers.
```

**Give the app its launcher icon:**

```text
Use skills/weft-icon. Generate an Android adaptive icon, an iOS AppIcon, and Desktop/Web icons with
npx --yes github:run-spot/iconkit-cli from the app's own mark, place them in
androidApp/src/main/res and iosApp/iosApp/Assets.xcassets/AppIcon.appiconset, reference
@mipmap/ic_launcher and @mipmap/ic_launcher_round in the manifest, and show me preview.png before
committing.
```

**Ship a minified release build:**

```text
Use skills/weft-r8. Turn on isMinifyEnabled and isShrinkResources for the androidApp release build
with getDefaultProguardFile("proguard-android-optimize.txt") and proguard-rules.pro, add only the
keeps this app's installed capabilities need, build assembleRelease, report the DEX size and method
count against debug and an empty missing_rules.txt, then exercise the app on a release-mode device
and tell me which capabilities you verified.
```

**Review this project against the harness:**

```text
Use skills/weft-review. Run python3 scripts/weft.py verify --project <path> and ./gradlew check, read
AGENTS.md and the module AGENTS.md files, then list every blocking violation with file:line, ordered
by severity. Do not fix anything yet; report first.
```

**Bridge an Apple-only SDK:**

```text
Use skills/weft-apple-bridge and docs/architecture/apple-interop.md. We need <SDK> in the shared
module. Name the integration direction (SwiftPM import, framework export, or façade), state the
KGP/Xcode tuple it needs, and record a policy blocker instead of adding a dependency the policy does
not allow.
```

**Check a repository against Weft harness rules before contributing:**

```text
Read AGENTS.md and run ./scripts/verify.sh and ./gradlew verify. Report each failure with the task
name, the file, and the rule it broke. If you changed a contract, update profiles, scaffold behavior,
docs, skills, and module milestones together, as AGENTS.md requires.
```

### Harness commands

```bash
python3 scripts/weft.py profiles                                  # list the six profiles
python3 scripts/weft.py plan --profile <id> [--targets ...]        # print the resolved plan
python3 scripts/weft.py scaffold --profile <id> --name <kebab> \
    --output <path> --design-system <montage|material3|miuix> [--targets ...]
python3 scripts/weft.py verify --project <path>                    # verify a generated project
python3 scripts/weft.py verify                                     # verify this repository
./gradlew verify                                                   # every library, plugin, and BOM check
./gradlew verifyWeftPlugins verifyWeftAgents verifyWeftTargets      # in an app; also part of `check`
./gradlew verifyWeftDependencies                                   # whitelist, on by default in Weft apps
./gradlew verifyWeftHealth                                         # network probes, run on request
./scripts/verify.sh                                                # profiles, docs, skills, links, modules
```

`--targets` accepts any combination of `android`, `ios`, `desktop` (`jvm`), and `wasm` (`web`); the default is `android,ios`. `--design-system` defaults to `montage` when unspecified.

### Rules you must not break

- Exactly one design system per app, declared as one `:weft-designsystem:*` leaf and installed once. Screens use `Weft*` components and `WeftTheme` tokens from `:weft-core`, never the underlying library.
- Navigation is Navigation 3 through `:weft-navigation` only. No Compose Navigation, Voyager, or Decompose, and no app-owned back stack.
- The runtime is built from contributions (`Weft(List<WeftContribution>)` or `@Single fun weft(contributions: List<WeftContribution>)`), not by enumerating `install(...)` in app code. A deliberate exception needs a marker comment with a reason: `WEFT_ALLOW_MANUAL_KOIN_DSL`, `WEFT_ALLOW_MANUAL_WEFT_INSTALL`, `WEFT_ALLOW_SHARED_BINDING`, `WEFT_ALLOW_DETACHED_CONTRIBUTION`.
- Every concrete `@Composable` needs `@Preview @Composable` coverage with deterministic, network-free state. A non-previewable adapter takes function-level `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` with `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` directly above it.
- Kotlin owns app startup, screens, and logic. Swift is a thin Xcode bootstrap, widgets/extensions, or an Objective-C-visible SDK façade.
- `commonMain` never exposes Android framework or Apple SDK types.
- Credentials live in Gradle properties or GitHub Actions secrets, never in tracked files.

Full rules and their rationale: [`AGENTS.md`](AGENTS.md), [`docs/architecture/dependency-policy.md`](docs/architecture/dependency-policy.md), [`docs/harness.md`](docs/harness.md).

## Targets

Weft apps ship to any combination of four platforms. The scaffold generates the matching shell and entry point, and `verifyWeftTargets` keeps them honest.

| Target | `--targets` id | Shell | Entry point | HTTP engine |
| --- | --- | --- | --- | --- |
| Android | `android` | `androidApp/` | `MainActivity.kt` with `setContent` | `ktor-client-okhttp` |
| iOS | `ios` | `iosApp/` | `iOSApp.swift` + `ContentView.swift` (`ComposeUIViewController`) | `ktor-client-darwin` |
| Desktop (JVM) | `desktop` (`jvm`) | `desktopApp/` | Compose for Desktop `application { mainClass }` + `fun main(` | `ktor-client-cio` |
| Web (Wasm) | `wasm` (`web`) | `webApp/` | `Main.kt` with `ComposeViewport` + `index.html` | `ktor-client-js` |

A Web target deliberately keeps `wasmJs()` without a browser test environment: enabling one injects project repositories and fails `FAIL_ON_PROJECT_REPOS`. It also pins Compose Resources to the catalog's Compose version (the Web shell declares `libs.compose.components.resources`), because a reader older than 1.12 dereferences `wasmExports` — an identifier the Kotlin 2.5.0 Web glue no longer defines — and leaves the page blank; `scripts/verify_compose_resources.py` fails a Web build that drifts. On Weft 0.9.1 or newer no `wasmExports` shim is needed in `Main.kt`, so delete any shim a 0.9.0 app still carries.

## Modules

The repository hosts the app harness plus independent KMP bridge libraries. A capability module owns a `WeftContribution`; the app aggregates them.

| Module | Published as | Provides | Android | iOS | Desktop | Web |
| --- | --- | --- | --- | --- | --- | --- |
| `:weft-core` | `weft-core` | Plugin contract (`Weft`, `WeftConfig`, `WeftPlugin`, `WeftContribution`), design-system contract (`WeftDesignSystem`, `WeftTheme` tokens, `Weft*` components: text and `WeftAnnotatedText`, buttons (`WeftButtonVariant.Glass` is a request for the platform's own glass material), fields, cards, top bar, list item, chip, skeleton, state view, bottom navigation, sheets, dialog, action sheet, snackbar, scaffold), `LocalWeft`/`WeftApp`, provider-neutral map model | ✓ | ✓ | ✓ | ✓ |
| `:weft-navigation` | `weft-navigation` | Navigation 3 host (`WeftNavHost`), `WeftNavEntry`/`WeftNavRoute`, `WeftNavController` with back-stack publication, attach signal, and route interceptors, the back-stack result contract (`WeftNavResult`, `WeftNavResultRegistry`, `popWithResult`, `rememberWeftNavResult`), saved-state config, `WeftNavTransitions` | ✓ | ✓ | ✓ | ✓ |
| `:weft-designsystem:montage` | `weft-designsystem-montage` | Montage KMP leaf — the default design system | ✓ | ✓ | ✓ | ✓ |
| `:weft-designsystem:material3` | `weft-designsystem-material3` | Compose Material 3 leaf | ✓ | ✓ | ✓ | ✓ |
| `:weft-designsystem:miuix` | `weft-designsystem-miuix` | MIUIX leaf | ✓ | ✓ | ✓ | ✓ |
| `:weft-map:kakaomap` | `weft-kakaomap` | Kakao Maps surface, camera commands, markers, polyline/polygon/circle, map callbacks | ✓ | ✓ | stub | stub |
| `:weft-map:navermap` | `weft-navermap` | Naver Maps surface with the same provider-neutral overlay contract | ✓ | ✓ | stub | stub |
| `:weft-sensor:gps` | `weft-gps` | `GpsPlugin` location streams with distance filtering | ✓ | ✓ | — | ✓ |
| `:weft-login` | `weft-login` | Supabase Auth (PKCE) and per-platform token storage | ✓ | ✓ | ✓ | ✓ |
| `:weft-push` | `weft-push` | Firebase registration (FID) and notification presentation on mobile, OS presenters with an optional SSE/WebSocket stream on Desktop, and a service worker with Web Push on Web | ✓ | ✓ | ✓ | ✓ |
| `:weft-bluetooth` | `weft-bluetooth` | BLE central scanning and GATT communication | ✓ | ✓ | — | ✓ |
| `:weft-game:unity` | `weft-game-unity` | `WeftGameEngine` capability: reflective `UnityPlayer` on Android, app-supplied `UnityFramework` bridge on iOS, `WeftGameView` with a Compose HUD | ✓ | ✓ | stub | stub |
| `:weft-game:bevy` | `weft-game-bevy` | `WeftGameEngine` capability: `SurfaceView` + `ANativeWindow` into an app-built Rust Bevy runtime on Android, `Unsupported` elsewhere, `BevyRuntime` frame stats for the HUD | ✓ | stub | stub | stub |
| `:weft-audio:system` | `weft-audio-system` | `WeftAudioEngine` capability: `SoundPool` one-shots and parameterised loops plus `MediaPlayer` music and `AudioManager` focus on Android, `Unavailable` on iOS/Desktop/Web, packaged assets only | ✓ | — | — | — |
| `:weft-webview` | `weft-webview` | System web view: Android `WebView`, iOS `WKWebView`, Desktop `WKWebView`/WebView2/WebKitGTK, browser frame; observable state, navigator, callbacks, keyed view pooling | ✓ | ✓ | ✓ | ✓ |
| `:weft-billing` | `weft-billing` | `PurchaseManager` over Google Play Billing and StoreKit 2, with a hosted web checkout for Desktop and Web and a `WeftPurchaseButton` | ✓ | ✓ | ✓ | ✓ |
| `:weft-ads` | `weft-ads` | AdMob banner, interstitial, and rewarded ads with a shared Compose surface, a Desktop banner provider, and a Web AdSense/HTML slot provider | ✓ | ✓ | provider | provider |
| `:weft-media` | `weft-media` | System photo picker and camera with one resize and re-encode step: Android `PickVisualMedia`/`TakePicture` + `Bitmap`, iOS `PHPickerViewController`/`UIImagePickerController` + `UIImage`, Desktop ImageIO | ✓ | ✓ | unsupported | unsupported |
| `:weft-biometrics` | `weft-biometrics` | `BiometricPrompt`/`LAContext` prompt plus an Android Keystore and iOS Keychain secure store, with an app-supplied Desktop store and explicit `Unsupported` runtimes | ✓ | ✓ | stub | stub |
| `:weft-share` | `weft-share` | System share sheet (Android chooser with `FileProvider` files, iOS `UIActivityViewController`, the AWT clipboard on Desktop, `navigator.share` on the Web) plus the `URI -> NavKey` deep-link bridge with patterns, guards, and a host-aware handler | ✓ | ✓ | clipboard | provider |
| `:weft-analytics` | `weft-analytics` | `AnalyticsPlugin` over Firebase Analytics and Crashlytics on Android, Firebase Analytics on iOS, `gtag` on the Web, and a no-sink Desktop adapter: events, screens, identity, provider limits, consent buffering, and a previous-run crash sentinel | ✓ | ✓ | no sink | gtag |
| `:weft-live` | `weft-live` | Live activities: Android Live Update notifications, Apple ActivityKit | ✓ | ✓ | — | — |
| `:weft-gradle-plugin` | `weft-gradle-plugin` | `run.thespot.weft.verify` — the five `verifyWeft*` tasks | JVM build plugin | | | |
| `:weft-bom` | `weft-bom` | Version constraints for the libraries above | metadata only | | | |

`✓` means the capability has a working runtime; `stub` means the target compiles and keeps one shared composition root, but the capability reports itself unsupported; `—` means the target is not published for that module. Map providers fall back to an unsupported placeholder surface on Desktop and Web because neither has a Kakao or Naver maps SDK, and the Unity leaf does the same because a Unity export carries no Desktop JVM or browser player. The Bevy leaf runs only on Android: its native runtime is built from `weft-game/bevy/runtime` and packaged by the app, so every other target reports `Unsupported`. GPS uses the W3C Geolocation API and Bluetooth uses Web Bluetooth (Chromium, secure context) on Web. Push uses FCM on Android and iOS, the operating system's own presenter plus an optional remote stream on Desktop, and a service worker with a Web Push subscription on Web. Login stores tokens in Android Restore Credentials / iOS Keychain on mobile, owner-only files on Desktop, and `localStorage` on Web.

Kakao uses Android Maps SDK 2.15.2 and iOS SwiftPM package 2.12.19. Naver uses Android `com.naver.maps:map-sdk:3.24.1` and iOS `NMapsMap` 3.24.1. Both providers declare `type = MapPlugin::class`, so `weft.get<MapPlugin>()` returns whichever was installed and a second install fails with `DuplicateWeftPluginException`.

### The runtime in one screen

```kotlin
@Module
@Configuration
class AppWeftModule {
    @Single
    fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)
}

setContent {
    WeftApp(weft) {
        val theme = LocalWeftTheme.current          // colours, spacing, shapes, typography
        val mapState = rememberWeftMapState(CameraPosition(LatLng(37.5665, 126.9780), zoom = 15f))
        WeftMap(state = mapState) {
            Marker(MapMarker(id = "city-hall", position = LatLng(37.5665, 126.9780)))
            Polyline(id = "route", points = listOf(LatLng(37.5665, 126.9780), LatLng(37.5700, 126.9820)))
        }
    }
}
```

Composables read the runtime from `LocalWeft.current` rather than taking a `Weft` parameter. Reading it outside `WeftApp` fails during composition with a message naming the wrapper — the intended signal, and how a preview or UI test injects a fake runtime.

## Published artifacts

Latest published release: **0.12.1**. It publishes the whole coordinated set: `weft-core`, the map and sensor leaves (`weft-kakaomap`, `weft-navermap`, `weft-gps`), the design-system leaves (`weft-designsystem-montage`, `weft-designsystem-material3`, `weft-designsystem-miuix`), the capability leaves (`weft-login`, `weft-push`, `weft-bluetooth`, `weft-navigation`, `weft-webview`), the commerce leaves (`weft-billing`, `weft-ads`), the capture, security, sharing, and analytics leaves (`weft-media`, `weft-biometrics`, `weft-share`, `weft-analytics`), the game engines (`weft-game-unity`, `weft-game-bevy`), the system audio engine (`weft-audio-system`), the animation leaf (`weft-rive`), `weft-live`, and the `weft-gradle-plugin` (`run.thespot.weft.verify`), with the Android, iOS, Desktop, and Web publications each leaf supports. The platform `weft-bom` follows a calendar version, so release `0.12.1` ships as `weft-bom:2026.12.18`.

```kotlin
dependencies {
    implementation(platform("run.thespot.weft:weft-bom:2026.12.18"))
    implementation("run.thespot.weft:weft-core")
    implementation("run.thespot.weft:weft-kakaomap")
}
```

Configure the repository for the provider you use alongside Google and Maven Central:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://devrepo.kakao.com/nexus/repository/kakaomap-releases/") // Kakao
        maven("https://repository.map.naver.com/archive/maven")                // Naver
    }
}
```

Releases are tag-driven: pushing a `MAJOR.MINOR.PATCH` tag runs `.github/workflows/publish.yml`, which publishes every library, the Gradle plugin, and the BOM through one auto-released Central Portal deployment. The libraries take the tag's semantic version; the BOM takes `BOM_VERSION_NAME` from `gradle.properties` and constrains them to the tag. Published coordinates are immutable. See [Maven Central publishing](docs/architecture/maven-central-publishing.md).

## Install the Weft App Builder plugin

All three clients load the same `weft-app-builder` skill. The plugin adds no MCP server, hooks, or provider credentials. Run these commands from the root of a Weft checkout:

| Client | Install | Use in a new session |
| --- | --- | --- |
| Codex | `codex plugin marketplace add .`, then `codex plugin add weft-app-builder@weft-local` | Invoke `$weft-app-builder`. |
| Claude Code | `claude plugin marketplace add ./`, then `claude plugin install weft-app-builder@weft-local` | Run `/weft-app-builder:weft-app-builder`. |
| Gemini CLI | `gemini extensions install ./plugins/weft-app-builder` | Check `/skills list`, then ask Gemini to use the `weft-app-builder` skill. |

The plugin includes the skill and its reference, not the scaffold CLI or the full architecture docs. Keep the checkout available for `scripts/weft.py` and the latest docs when planning or scaffolding another project. Gemini CLI copies local extensions on install; reinstall from the updated checkout to pick up changes.

See the [harness documentation](docs/harness.md#app-builder-plugin) for packaging details.

## Repository map

```text
AGENTS.md              workflow, invariants, module map — read first
docs/                  architecture decisions; the source of truth
skills/                fifteen agent skills (scaffold, architect, ui, product-research, korean-ui, design-spec, review, apple-bridge, game, game-bevy, audio, icon, assetkit, r8, performance)
plugins/               shared App Builder package for Codex, Claude Code, and Gemini CLI
harness/               profiles, dependency-policy.json, fixtures
scripts/weft.py        profiles / plan / scaffold / verify CLI
scripts/verify.sh      repo verification: profiles, docs, skills, links, module landmarks
build-logic/           weft.* Gradle conventions (KMP, Desktop+Wasm, Compose, Koin, publishing)
weft-core, weft-navigation, weft-designsystem/*, weft-map/*, weft-sensor/*, weft-game/*, weft-login,
weft-push, weft-bluetooth, weft-webview, weft-billing, weft-live, weft-ads, weft-media, weft-biometrics, weft-share, weft-analytics, weft-gradle-plugin, weft-bom
demo/                  Android, iOS and Web consumer of the released Maven Central artifacts
```

## Documentation

- [Direction and delivery plan](docs/direction.md)
- [Choosing a project shape](docs/architecture/project-shapes.md)
- [Module layout](docs/architecture/module-layout.md)
- [Navigation 3 and transition policy](docs/architecture/navigation.md)
- [Map APIs and provider support](docs/architecture/maps.md)
- [Sensor capabilities](docs/architecture/sensors.md)
- [Bluetooth capability](docs/architecture/bluetooth.md)
- [Supabase login](docs/architecture/login.md)
- [Push notifications](docs/architecture/push-notifications.md)
- [Billing and purchases](docs/architecture/billing.md)
- [Ads: AdMob, Desktop banner providers, and Web AdSense slots](docs/architecture/ads.md)
- [Performance, screen states, and loading](docs/architecture/performance.md)
- [Media: photo picker, camera, and image transforms](docs/architecture/media.md)
- [Biometrics and the platform secure store](docs/architecture/biometrics.md)
- [Sharing and deep links](docs/architecture/share.md)
- [Analytics and crash reporting](docs/architecture/analytics.md)
- [WebView capability and keyed pooling](docs/architecture/webview.md)
- [Game engines](docs/architecture/games.md)
- [Apple interop and distribution](docs/architecture/apple-interop.md)
- [Bridge library contract](docs/architecture/bridge-library.md)
- [Bridge library modules](docs/architecture/library-modules.md)
- [Maven Central publishing](docs/architecture/maven-central-publishing.md)
- [Backend choices and PKCE](docs/architecture/backend.md)
- [Application dependency policy](docs/architecture/dependency-policy.md)
- [Toolchain policy](docs/architecture/toolchain-policy.md)
- [Harness design and profiles](docs/harness.md)
- [Open questions](docs/open-questions.md)

## Contributing

Run `./scripts/verify.sh` and `./gradlew verify` before proposing changes, and read [AGENTS.md](AGENTS.md) for the repository workflow. Write tracked content in English — documentation, skills, CLI output, and release notes. Weft is licensed under the [Apache License 2.0](LICENSE).
