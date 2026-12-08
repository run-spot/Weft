# Toolchain version policy

Do not copy version numbers without recording the Kotlin Gradle Plugin, Gradle, AGP, Xcode, and Compose Multiplatform tuple and its validation status.

## Support states

- **officially-supported:** The official Kotlin compatibility guide includes the tuple, and Weft CI has built it.
- **observed:** An external project or Weft example uses the version. Weft does not claim support.
- **candidate:** The official range or Weft CI validation is still being checked.
- **unsupported:** Documentation or builds show the tuple cannot be used.

Do not use these labels interchangeably. The ranges below were checked on 2026-11-26 and must be refreshed from official docs.

## AGP 9+

For AGP 9+, keep the Android application shell and KMP Android library target in separate modules. Use Google's com.android.kotlin.multiplatform.library plugin for the KMP Android target and keep the Android app module on com.android.application. Do not copy the old com.android.library plus KMP setup into a new profile.

The Kotlin compatibility guide lists Kotlin 2.5.0 with Gradle 8.14–9.8.1, AGP 8.8.2–9.4.1, and Xcode 27.0 (checked 2026-12-08), and lists Kotlin 2.4.20–2.4.21 with Gradle 7.6.3–9.7.0, AGP 8.5.2–9.3.1, and Xcode 26.4. Select an exact tuple within the published range, then require Weft Android and iOS CI before marking it officially-supported.

Weft pins Kotlin 2.5.0 with Gradle 9.7.0 and AGP 9.3.1, both inside the 2.5.0 ranges. The Apple build hosts run Xcode 26.3, below the 27.0 the guide names for 2.5.0, so the iOS result is a measured Weft result, not an officially listed tuple. Kotlin 2.5.0 also reports an unconditional deprecation warning for `androidTarget`; Weft declares its Android KMP targets with `com.android.kotlin.multiplatform.library` and its `android { }` block, so the warning does not apply.

Kotlin/Native 2.5.0 accepts only Linux x86_64, Windows x86_64, and macOS arm64 as host platforms, and a macOS x86_64 host disables every Kotlin/Native target. The Intel build Mac (macOS 15.7, x86_64) therefore cannot compile or link the Apple targets on 2.5.0: the Gradle run finishes with every `compileKotlinIos*` and `linkDebugFrameworkIos*` task `SKIPPED` and the "host platform is not supported by Kotlin/Native" warning. Until a macOS arm64 host is available, the iOS gate belongs to an Apple Silicon runner such as GitHub's `macos-26`.

## Weft bridge-library baseline

The bridge-library build pins Kotlin 2.5.0, Gradle 9.7.0, and AGP 9.3.1, with Android compile SDK 37, min SDK 24, and JVM target 17. Compose 1.12 requires compileSdk 37, and AGP 9.3 supports API 37. Keep the tuple **candidate** until repository CI builds the Android and Apple targets and separate consumers validate the publications. The 2.5.0 tuple cleared the first of those gates on its upgrade pull request: Linux `verify` built the JVM, Android, and Wasm targets (4m41s) and `macos-26` `verify-apple` compiled and linked the Apple targets (28m0s) on the same commit. Separate consumer validation is still open. The Kakao leaf is the first implemented provider; local checks are not a full platform compatibility claim.

## Design-system compatibility observation (2026-12-03)

Measured on macOS x86_64 with AGP 9.3.1 and Gradle 9.7.0: `weft-core`, `weft-designsystem-montage` (`montage-kmp:0.0.12`), `weft-designsystem-material3` (`org.jetbrains.compose.material3:material3:1.9.0`), and `weft-designsystem-miuix` (`top.yukonga.miuix.kmp:miuix-ui:0.9.4`) compile for the iOS simulator target on Kotlin 2.4.21 / Compose Multiplatform 1.12.1. Montage needs Compose runtime/UI 1.12.1 as explicit dependencies; Material 3 1.9.0 declares Compose 1.9.1 as its runtime dependency, which resolves up to the app's 1.12.1 line; MIUIX 0.9.4 declares Compose foundation 1.12.0. The root `verify` build is the support claim, not this observation alone.
Measured module metadata declares Compose runtime, UI, foundation, and Material3 dependencies with `implementation` scope only; consumer compile visibility is not exported by those declarations.
Unverified: iOS target consumption and the Kotlin 2.2.20 / Compose Multiplatform 1.10.0 tuple.

## SwiftPM import compatibility gate

Kotlin's SwiftPM import guide labels the feature Alpha and currently names KGP 2.5.0. Weft's Kakao pilot demonstrated a local import on the earlier tuple (KGP 2.4.21, Gradle 9.7.0, AGP 9.3.1, Xcode 26.3, KakaoMapsSDK-SPM 2.12.19) and has not been re-run on 2.5.0: device and simulator framework compilation/linking and an Xcode simulator consumer build passed, and the built frameworks/consumer target report iOS 13.0. The Xcode fixture also verified the SDK resource bundle. This is **observed**, not officially-supported: the implementation overrides Kotlin 2.4's default iOS 15 minimum for this leaf, test sources compile but simulator runtime tests are unavailable on the Intel build host, and remote Maven-consumer plus Apple Silicon CI validation remain release gates. Keep SwiftPM-backed libraries as candidates until those gates pass.

## Version update procedure

1. Check the Kotlin KMP compatibility guide for KGP, Gradle, AGP, and Xcode ranges.
2. Check Android's KMP library plugin documentation.
3. Check Compose Multiplatform compatibility for the selected Kotlin version.
4. Check that the selected Kotlin/KSP/Ktorfit and Kotlin/Koin Compiler Plugin versions are compatible; these use separate code-generation paths.
5. Check the selected design system library's published Kotlin and Compose Multiplatform target requirements.
6. Build both CMP and KMP-core profiles on macOS CI, including Ktorfit generation, Koin graph validation, and design-system UI compilation (Montage, Material 3, or MIUIX).
7. Keep unverified combinations as candidates; do not promote them to defaults.
8. Record the review date, documentation URLs, exact version tuple, and CI run.

## Sources

- [Kotlin Multiplatform compatibility guide](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)
- [AGP 9 migration for multiplatform projects](https://kotlinlang.org/docs/multiplatform/multiplatform-project-agp-9-migration.html)
- [Android KMP library plugin](https://developer.android.com/kotlin/multiplatform/plugin)
- [Compose Multiplatform compatibility and releases](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)
- [Jetpack Compose compiler and dependency setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler)
- [Ktorfit installation and KMP setup](https://foso.github.io/Ktorfit/installation/)
- [Koin Compiler Plugin requirements](https://insert-koin.io/docs/intro/koin-compiler-plugin/)
- [Montage KMP design system](https://github.com/run-spot/montage-kmp)
- [Android Gradle Plugin 9.3 release notes](https://developer.android.com/build/releases/agp-9-3-0-release-notes)
- [SwiftPM dependencies in KMP modules](https://kotlinlang.org/docs/multiplatform/multiplatform-spm-import.html)
- [Android API and AGP compatibility](https://developer.android.com/studio/releases)
