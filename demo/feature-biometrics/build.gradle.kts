@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    android {
        namespace = "run.thespot.weft.demo.feature.biometrics"
        compileSdk = 37
        // Montage, the default demo design system, declares Android minSdk 26.
        minSdk = 26

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.configureEach {
            // weft-biometrics links its Swift facade, whose package declares iOS 16.1, so every demo
            // framework states the same deployment target instead of lowering the app to 13.0.
            freeCompilerArgs += "-Xoverride-konan-properties=minVersion.ios=16.1"
        }
    }

    // The Web shell renders the same screens in the browser; the demo's Pages deployment builds it.
    // Every Web module declares the browser environment because the npm install that bundles the
    // page collects one package.json per module; only :composeApp links an executable.
    wasmJs {
        browser()
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":demo-core"))
            implementation("run.thespot.weft:weft-biometrics:0.10.0")
        }
    }
}
