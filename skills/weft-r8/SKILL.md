---
name: weft-r8
description: "Ship the release build of a Weft app with R8 obfuscation, DEX shrinking, and resource shrinking: which keeps belong in the app and which belong to a library, the keeps Weft code needs for Bevy JNI callbacks, Unity reflection, the WebView JavaScript bridge, serialization routes, and push services, R8 full mode, res/raw/keep.xml, and the mapping.txt and DEX checks that prove the build still runs."
---

# Weft R8

A release build is not the debug build with a different signing key. R8 renames every class it can,
removes every member nothing reaches, and the resource shrinker deletes resources nothing appears to
use. Compose, Koin, and Navigation 3 survive that because the app calls them directly. What breaks is
what is reached **by name**: a JNI callback, a JavaScript method, a reflective SDK entry point, a
component the manifest names and no line of code touches. A Weft app has one of each as soon as it
installs a game engine, a web surface, a map, and push, so this work is done once per app, before the
first store upload, and re-checked whenever a capability is added.

Use this skill when an app turns on `isMinifyEnabled`/`isShrinkResources` for the first time, when
an app adds an engine, map, push, or web surface, or when a release-only crash is reported.

Read the capability's own document before writing its rule: [games](../../docs/architecture/games.md)
owns the Unity keeps, [webview](../../docs/architecture/webview.md) the JavaScript channel,
[navigation](../../docs/architecture/navigation.md) the route serialization, and
[push notifications](../../docs/architecture/push-notifications.md) the FCM service. This skill
decides where a keep lives, what the default configuration already covers, and what proves the result.
It adds no dependency: every rule below configures the build the app already has, and a library that
would need a new artifact for shrinking is a
[dependency policy](../../docs/architecture/dependency-policy.md) change, not a release step.

## The rule that decides the shape of the work

Three decisions, in this order, and each one has an owner:

1. **Who shrinks.** The application module only - the Gradle module that owns `AndroidManifest.xml`
   (`androidApp/` in a scaffolded app, `composeApp/` in the CMP profile that keeps its manifest
   there). Weft's library leaves are Android KMP libraries: they publish no build type and no
   minified variant, so nothing in `run.thespot.weft:*` can be "shrunk" on its own.
2. **Where a keep lives.** A keep belongs to whoever can prove the need. A member the app's own code
   reaches by name goes in the app's `proguard-rules.pro`. A member a library reaches inside itself
   goes in that library's consumer keep rules, so every consumer inherits it. A member a vendor SDK
   reaches goes in the vendor's AAR, which already ships it - do not restate it.
3. **What proves it.** `mapping.txt` (what changed name), an empty `missing_rules.txt` (what the
   configuration got wrong), and the capability exercised on a device built in release mode.
   `assembleRelease` succeeding proves none of these.

Two habits break this: `-keep class ** { *; }` or `-keep class run.thespot.** { *; }`, which turns
R8 off while still paying for it, and `-dontobfuscate`/`-dontoptimize` used as a fix, which hides the
one member that was actually unnamed instead of naming it. If a release failure cannot be explained
by a named member, say so and report it - do not widen a keep to make it go away.

A Weft leaf that owns a surface reached by name should carry that keep itself, so every consumer
inherits it instead of rediscovering it. In a library built with the AGP 9 KMP plugin the place is
the optimization DSL - `androidLibrary { }` has no `consumerProguardFiles(...)`, and a pasted
`consumerProguardFiles("consumer-rules.pro")` does not compile there:

```kotlin
// weft-<capability>/build.gradle.kts, inside
kotlin { android { optimization { consumerKeepRules { files("consumer-rules.pro") } } } }
```

No leaf in this repository declares consumer keep rules today, so an app that turns minification on
carries the keeps in the next section itself. When a leaf gains one, verify it reached the published
AAR (`unzip -l weft-<capability>-<version>.aar | grep -i proguard`) before removing the app rule.

## Turn it on in the app

```kotlin
// androidApp/build.gradle.kts
android {
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}
```

- The keep file is `androidApp/proguard-rules.pro` beside the module that owns the manifest. A
  project that only has `composeApp/` keeps it there. Do not put app rules in a library module and do
  not add a second keep file per feature.
- On AGP 9 the default file must be the `-optimize` one: `getDefaultProguardFile("proguard-android.txt")`
  is refused because that file carries `-dontoptimize`. The same release block written with the AGP 9
  optimization DSL is `optimization { keepRules { includeDefault = true; files("proguard-rules.pro") } }`;
  keep `proguardFiles(...)` when the app must also build on AGP 8.
- `isShrinkResources` requires `isMinifyEnabled`. Turning it on alone fails the build, which is the
  right order: resource shrinking is defined by what the shrunk code still references.
- Never enable either flag on `debug`. Compose previews, `@Preview` rendering, and every
  `WEFT_MISSING_COMPOSE_PREVIEW`-suppressed adapter assume readable names and a fast build.

## What the default configuration already keeps

R8 does not start empty: AGP ships a default rules file, and dependency AARs and jars contribute
theirs. Know these before writing a rule, because half of the "R8 broke my app" list is already
handled and the other half looks handled but is not.

| Already kept | By | Consequence for a Weft app |
| --- | --- | --- |
| Class names and native method names of any class declaring a `native` method | AGP's default `proguard-common.txt` (`-keepclasseswithmembernames,includedescriptorclasses`) | `run.thespot.weft.game.bevy.BevyNative` keeps the JVM names the Rust symbols are derived from |
| `@android.webkit.JavascriptInterface` methods | same file | `:weft-webview`'s `postMessage` survives; its class may be renamed, which is fine because the bridge is registered as an instance |
| `RuntimeVisibleAnnotations` and `AnnotationDefault` attributes | same file | `@Serializable` stays readable at runtime |
| Manifest components: activities, services, receivers, providers | AAPT2's generated `aapt_rules.txt` | `:weft-push`'s `WeftFirebaseMessagingService` and the app's activity keep their names |
| `Parcelable.CREATOR`, enum `values()`/`valueOf`, `View` setters | same default file | Parceled models and XML `onClick` keep working |
| `@Serializable` `Companion`, generated `$$serializer.serializer()`, `$$serializer` descriptors | the `kotlinx.serialization` core artifact (1.11.0) ships `META-INF/com.android.tools/r8/*.pro` inside it | `WeftNavRoute`'s `serializer()` lookup works; no rule of your own is needed |

The first five rows come from the default file the release block above names with
`getDefaultProguardFile(...)`; a build that lists only its own `proguard-rules.pro` gets none of them.
The last row comes from the artifact itself and applies either way.

The last row is why a serialization keep rule must never be written by hand: the library's rules are
conditional on the annotation, and a hand-written `-keep class **$$serializer { *; }` either does
nothing or keeps every serializer in the app.

Before writing a rule for a vendor SDK, look at what the SDK shipped:

```bash
unzip -l ~/.gradle/caches/modules-2/files-2.1/<group>/<artifact>/<version>/*.aar | grep -i proguard
# consumer rules appear as proguard.txt, or META-INF/com.android.tools/r8/*.pro inside classes.jar
```

- `com.naver.maps:map-sdk:3.24.1` ships `proguard.txt` that keeps its `@NativeApi` members, its
  `native` methods, Gson, and two geometry models. Nothing extra is needed for a map screen.
- `com.kakao.maps.open:android:2.15.2` ships none. Its native library binds 691 `Java_com_kakao_*`
  symbols by name, so the SDK's own JNI-declaring classes depend on the default native rule above.
- `com.google.firebase:firebase-messaging:26.0.2` ships none: the service class is kept through the
  manifest, and its callbacks are dispatched inside the SDK.
- `io.insert-koin:koin-core:4.2.2` ships none and needs none: the Koin compiler plugin generates the
  module code, plugin lookup is a `KClass` key, and obfuscation renames both sides of that key
  together.

## The keeps a Weft app needs

Copy the block for the capabilities the app actually installed, and nothing else.

### `:weft-game:bevy` - the JNI callback (mandatory)

The Rust loop calls four methods on the Kotlin object it was handed, by name and signature
(`runtime/src/ffi.rs` hands the object to `bridge::install_callback`, and `runtime/src/bridge.rs`
calls `onReady`, `onFrame`, `onMessage`, `onError`). R8 cannot see those calls, and the failure is
swallowed (`let _ = env.call_method(...)`), so an obfuscated build does not crash: the surface stays
in `Loading` or the HUD never sees a frame. [The Bevy skill](../weft-game-bevy/SKILL.md) owns that
wiring; this section owns the keep.

```proguard
# Called by name from libweft_bevy_runtime.so; JNI cannot see the rename.
-keepclassmembers class run.thespot.weft.game.bevy.BevyNativeCallback {
    public void onReady();
    public void onFrame(float, long);
    public void onMessage(java.lang.String, java.lang.String, java.lang.String);
    public void onError(java.lang.String);
}
```

`BevyNative` itself needs no rule - the default native rule keeps it - but it must never be moved,
renamed by hand, or made `internal`, for the same reason the leaf's own guide gives.

### `:weft-game:unity` - the reflective player adapter

The app exports the Unity player and owns both the AAR and this rule; the leaf ships none.
`AndroidUnityPlayer` resolves `UnityPlayerForActivityOrService`/`UnityPlayer`, a constructor, the view
method, the lifecycle methods, and `UnitySendMessage(target, method, payload)` through reflection, so
every one of those names must survive:

```proguard
-keep class com.unity3d.player.** { *; }
```

Keep Unity's own `consumer-rules.pro` from the export as well; a stripped Unity class surfaces as a
`UnityGameException` naming the step that failed, not as a crash.

### `:weft-webview` - nothing

The JavaScript channel is one `@JavascriptInterface` object registered under an app-chosen name, and
the default rule keeps its method. The name in `WeftWebJsBridge(name = ...)` is a string the app and
the page agree on, so obfuscation cannot change it - but that also means the same channel works in a
minified build, and a broken page in a release build is a page problem, not an R8 one.

### `:weft-navigation` - nothing

Routes are `@Serializable` `NavKey`s and the polymorphic module is built from the entries' own
`KSerializer`s at runtime. `kotlinx-serialization`'s shipped rules cover the generated serializers.
What actually breaks this area is process-death restore, which no rule can fix: test it.

### `:weft-push` - the service, through the manifest

The leaf's manifest declares `WeftFirebaseMessagingService` under `com.google.firebase.MESSAGING_EVENT`,
so AAPT keeps it. An app that subclasses it must declare the subclass in its own manifest as well -
a subclass that only exists in Kotlin code is reached by nothing and will be removed. Verify with a
data-only message after obfuscation; a notification still appearing proves less than a processor
decision reaching the app.

### `:weft-map:kakaomap` and `:weft-map:navermap` - nothing by default, verify both

Neither provider needs an app rule: the app's map screen uses `WeftMap`, marker, and camera types
directly, and both SDKs ship (Naver) or rely on the default native rule (Kakao). Two things are
verified rather than assumed, because both fail quietly:

- A minified build renders the map and moves the camera. If it does not, keep the vendor package
  (`-keep class com.kakao.vectormap.** { *; }`) and say why in the report rather than keeping
  `com.kakao.**`.
- Naver's saved-state bridge resolves `androidx.savedstate.ViewTreeSavedStateRegistryOwner.get(View)`
  reflectively and returns `null` on failure, so a broken lookup looks like "the map forgets its
  camera after rotation". Test rotation and process death on the minified build.

### `:weft-login`, `:weft-bluetooth`, `:weft-sensor:gps`, `:weft-core`, `:weft-designsystem:*` - nothing

These are called directly, or through AndroidX and Play services artifacts that ship their own rules.
`CredentialManager`, `LocationManager`, and the BLE stack reflect over their own classes, not the
app's.

## R8 full mode

Full mode is the default and stays on. It is stricter than ProGuard's assumptions: it removes
annotations, does not keep default interface methods, and instantiates classes it can prove are only
used statically. In a Weft app its three effects are already accounted for above (annotation
attributes, the serialization rules, the named members). So:

- Do not set `android.enableR8.fullMode=false`. If a capability fails only in full mode, the missing
  rule is the answer, and the report names it.
- Do not reach for `-dontoptimize`. It disables the optimization passes the app is being measured on,
  and it hides the member that needed a name.
- `-keepattributes` is the tool when something reads an annotation at runtime. Add the single
  attribute, not `*`.

## Resources: `shrinkResources`

The resource shrinker runs after code shrinking and deletes resources that neither code nor other
resources reference. It follows `R.` references, the manifest, and XML attributes; it cannot see a
resource the app looks up by a string it builds at runtime (`resources.getIdentifier`, a name from a
server payload, `getIdentifier` inside a design-system helper).

- Weft's own UI reads resources through generated `R` references, so library resources are safe. The
  risk is app-owned resources addressed by name.
- List what must survive in `androidApp/src/main/res/raw/keep.xml`, and put the file in the app, not
  in a library (a library's `keep.xml` is not merged into the app's shrink step):

  ```xml
  <?xml version="1.0" encoding="utf-8"?>
  <resources xmlns:tools="http://schemas.android.com/tools"
      tools:keep="@drawable/demo_*,@layout/weft_demo_*"
      tools:discard="@layout/unused_legacy" />
  ```

- The default shrink mode is `safe`, which keeps a resource referenced by any resource name it finds
  in code. `tools:shrinkMode="strict"` deletes anything not reached from `tools:keep` and reachable
  references; use it only after the app enumerates every dynamically named resource, and never as a
  size experiment on a first release.
- `jniLibs`, `assets`, and WebView content are not part of the shrunk resource set; the Bevy `.so`
  and Weft's web assets survive untouched.

## `mapping.txt` and the reports

Every minified build writes a report directory. Read it before shipping:

```text
androidApp/build/outputs/mapping/release/
├── mapping.txt         # original -> obfuscated names; archive one per release
├── missing_rules.txt   # references R8 could not resolve; usually a rule naming an absent class
├── usage.txt           # what was removed
├── seeds.txt           # what the rules kept
└── configuration.txt   # the merged rule set, including every dependency's
```

- `missing_rules.txt` must be empty, or every entry must be explained in the report. Never silence
  an entry with `-dontwarn` unless the reference is genuinely optional at runtime and the code
  already handles its absence.
- Keep the `mapping.txt` for every release that reached testers or a store: Play Console needs it to
  deobfuscate crashes, and it cannot be regenerated. `retrace` it locally with
  `$ANDROID_HOME/cmdline-tools/latest/bin/retrace mapping.txt stacktrace.txt`, and add
  `-keepattributes SourceFile,LineNumberTable` when crash reports must show a file and line instead of
  a removed-frame stack.
- Confirm the names that must survive did: `grep -E '^(run\.thespot\.weft\.game\.bevy\.BevyNative|com\.unity3d\.player\.UnityPlayer) ->' mapping.txt`
  must show the same name on both sides of `->`.

## Prove the release build

Numbers first, then behavior. Both matter: a smaller DEX that no longer renders the map is a failed
release.

```bash
./gradlew :androidApp:assembleRelease          # or bundleRelease for Play

# DEX size and method count, debug vs release
unzip -l androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk | grep 'classes.*dex'
"$ANDROID_HOME"/cmdline-tools/latest/bin/apkanalyzer apk summary <apk>
"$ANDROID_HOME"/cmdline-tools/latest/bin/apkanalyzer dex references <apk> | tail -1
```

Record the uncompressed `classes*.dex` total and the referenced-method count for both builds, and
report the pair. An obfuscated build that is not smaller means the shrinker did not run (check the
build type the task actually assembled), and a method count still near 64K on a small app means a
dependency pulled in a graph the app never uses - report it, do not paper over it with `multiDex`.

Then install the release APK (`adb install -r <apk>`) and walk the capabilities the app installed:

1. Cold start reaches the first screen; the startup smoke test passes, so the Koin graph survived.
2. The map renders, a marker opens, the camera moves, and the camera position survives rotation and
   `adb shell am kill` followed by a relaunch.
3. A game surface leaves `Loading`: for Bevy that is the JNI callback rule working; for Unity, the
   player adapter.
4. A web page posts through the JavaScript channel and the app receives it.
5. A push message reaches the app's processor, not only the notification shade.
6. Sign-in completes, and the signed-in state survives a relaunch.

Report what was exercised and on which build. A release build that only compiled is reported as
compiled, never as verified.

## Modules and landmarks

This work adds no module and no `AGENTS.md` landmark. A keep file belongs to the module that owns the
manifest, next to the build script that turns minification on, so a review sees the rule and the flag
in one place. `./scripts/verify.sh` and `verifyWeftPlugins` read sources and never a `*.pro` file:
nothing in the harness catches a missing keep, which is why the device pass above is the gate.

## Verification commands

~~~bash
./scripts/verify.sh                                   # in the Weft repository
./gradlew :androidApp:assembleRelease                 # in the app
./gradlew :androidApp:bundleRelease
"$ANDROID_HOME"/cmdline-tools/latest/bin/apkanalyzer dex references <apk> | tail -1
$ANDROID_HOME/cmdline-tools/latest/bin/retrace build/outputs/mapping/release/mapping.txt crash.txt
~~~
