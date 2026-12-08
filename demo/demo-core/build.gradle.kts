import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    android {
        namespace = "run.thespot.weft.demo.core"
        compileSdk = 37
        // Montage, the default demo design system, declares Android minSdk 26.
        minSdk = 26

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.configureEach {
            freeCompilerArgs += "-Xoverride-konan-properties=minVersion.ios=16.1"
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Every demo feature compiles against the contract, the shared components, and the
            // Weft capabilities those components draw with.
            api(libs.compose.foundation)
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.ui.tooling.preview)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json)

            api("run.thespot.weft:weft-core:0.1.0-SNAPSHOT")
            api("run.thespot.weft:weft-navigation:0.1.0-SNAPSHOT")
            // The demo offers a runtime design-system switch, so all three leaves are on the demo
            // classpath. The app installs exactly one of them at a time.
            api("run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")
            api("run.thespot.weft:weft-designsystem-material3:0.1.0-SNAPSHOT")
            api("run.thespot.weft:weft-designsystem-miuix:0.1.0-SNAPSHOT")
            // The demo offers a runtime game-engine switch between the two published leaves, so the
            // switcher's installers name both engines here.
            api("run.thespot.weft:weft-game-unity:0.1.0-SNAPSHOT")
            api("run.thespot.weft:weft-game-bevy:0.1.0-SNAPSHOT")
            // The demo offers a runtime map-provider switch between the two published leaves, so the
            // switcher's installers name both providers here. The app installs one at a time.
            api("run.thespot.weft:weft-kakaomap:0.1.0-SNAPSHOT")
            api("run.thespot.weft:weft-navermap:0.1.0-SNAPSHOT")
            // DemoMediaStore keeps the images the media tour produced, so the app-level state names
            // the library's WeftPickedImage exactly as an app would when it hands bytes to an
            // upload or an export screen.
            api("run.thespot.weft:weft-media:0.1.0-SNAPSHOT")

            api(libs.koin.core)
            api(libs.koin.annotations)
            api(libs.koin.compose)
        }
    }
}
