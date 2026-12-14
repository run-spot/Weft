@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
    // The browser distribution needs this plugin to copy the Skiko runtime (skiko.mjs, skiko.wasm)
    // into the page folder; without it webpack fails to resolve './skiko.mjs'.
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    android {
        namespace = "run.thespot.weft.demo.shared"
        compileSdk = 37
        // Montage, the demo design system, declares Android minSdk 26.
        minSdk = 26

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }

        // The graph test resolves the real Koin application on the JVM, so the module needs the
        // Android host test variant.
        withHostTest {
            isReturnDefaultValues = true
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.configureEach {
            freeCompilerArgs += "-Xoverride-konan-properties=minVersion.ios=16.1"
        }
        target.binaries.framework {
            baseName = "WeftDemo"
            isStatic = true

            // `weft-game-bevy` on iOS is a thin Kotlin surface over a Rust crate the app links
            // itself, so the demo links the slice when it has been built next door with
            // `./gradlew :weft-game:bevy:buildBevyRustIos`. Without it, the iOS link stops on
            // `_weft_bevy_ios_create`, which is the documented signal that the runtime is missing;
            // the Android app packages the `.so` the same way.
            val slice = if (target.name == "iosSimulatorArm64") "ios-arm64-simulator" else "ios-arm64"
            val bevyRuntime = rootDir.resolve(
                "../weft-game/bevy/build/rust/ios/weft_bevy_runtime.xcframework/$slice/libweft_bevy_runtime.a",
            )
            if (bevyRuntime.exists()) {
                linkerOpts(
                    bevyRuntime.absolutePath,
                    "-framework", "Metal",
                    "-framework", "QuartzCore",
                    "-framework", "CoreGraphics",
                    "-framework", "CoreFoundation",
                    "-framework", "UIKit",
                    "-framework", "Foundation",
                )
            }
        }
    }

    // The browser shell the Pages deployment serves. `:composeApp:wasmJsBrowserDistribution` writes
    // the site to build/dist/wasmJs/productionExecutable, which is what the deploy workflow uploads.
    // The browser environment is what creates that task; the Node.js, Yarn, and Binaryen downloads
    // it enables are declared at the settings level, because this build fails on project-scoped
    // repositories (see demo/settings.gradle.kts).
    wasmJs {
        outputModuleName.set("weft-demo")
        browser {
            commonWebpackConfig {
                outputFileName = "weft-demo.js"
            }
            // The shared graph test runs on the JVM host; a browser test run would need a headless
            // browser on every machine that runs `check`, so the Web target only builds here.
            testTask {
                enabled = false
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.foundation)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)

            // The app owns the runtime, so it names the capability plugins it installs and the
            // feature modules whose demo entries Koin collects.
            api(project(":demo-core"))
            implementation(project(":feature-designsystem"))
            implementation(project(":feature-webview"))
            implementation(project(":feature-map"))
            implementation(project(":feature-navigation"))
            implementation(project(":feature-sensors"))
            implementation(project(":feature-push"))
            implementation(project(":feature-platform"))
            implementation(project(":feature-game-bevy"))
            implementation(project(":feature-ads"))
            implementation(project(":feature-billing"))
            implementation(project(":feature-media"))
            implementation(project(":feature-biometrics"))

            implementation("run.thespot.weft:weft-kakaomap:0.12.0")
            implementation("run.thespot.weft:weft-gps:0.12.0")
            implementation("run.thespot.weft:weft-bluetooth:0.12.0")
            implementation("run.thespot.weft:weft-push:0.12.0")
            implementation("run.thespot.weft:weft-game-unity:0.12.0")
            implementation("run.thespot.weft:weft-game-bevy:0.12.0")
            // The shell installs the biometric prompt, so it names the plugin itself.
            implementation("run.thespot.weft:weft-biometrics:0.12.0")

            implementation(libs.koin.core)
            implementation(libs.koin.annotations)
            implementation(libs.koin.compose)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
