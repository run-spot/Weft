plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.compose")
    id("weft.maven-publish")
}

mavenPublishing {
    coordinates(artifactId = "weft-rive")
}

// The iOS runtime is reached through the checked-in `WeftRiveKit` Swift façade for the same reason
// `weft-designsystem:montage` reaches the glass material that way: the current `RiveRuntime` API
// (`Rive`, `RiveUIView`, `ViewModelInstance`) is Swift-only, so Kotlin/Native can only see it through
// a package it compiles itself. A released artifact resolves the same sources through the root
// `Package.swift` catalog at its own release tag.
val weftRiveKitVersion = providers.gradleProperty("VERSION_NAME").orElse("0.1.0-SNAPSHOT").get()
val weftRiveUsesRemoteSwiftPackage = !weftRiveKitVersion.endsWith("-SNAPSHOT")

kotlin {
    // The leaf ships an app-facing framework like every other Apple-enabled module, so an Xcode
    // integration links one static framework per leaf.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftRive"
            isStatic = true
        }
    }

    swiftPMDependencies {
        // `discoverClangModulesImplicitly` stays out: the facade imports the vendor package itself, so
        // the runtime is invisible to the Kotlin build and only `WeftRiveKit` is.
        if (weftRiveUsesRemoteSwiftPackage) {
            swiftPackage(
                url = url("https://github.com/run-spot/Weft.git"),
                version = exact(weftRiveKitVersion),
                products = listOf(product("WeftRiveKit", platforms = setOf(iOS()))),
            )
        } else {
            localSwiftPackage(
                directory = project.layout.projectDirectory.dir("iosInterop/WeftRiveKit"),
                products = listOf("WeftRiveKit"),
            )
        }
        // rive-ios declares iOS 14.0; Weft's floor stays 16.1, so the higher value wins.
        iosMinimumDeploymentTarget.set("16.1")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            // A screen passes `WeftRiveFit`, `WeftRiveAlignment`, and a `BoxScope.() -> Unit` overlay
            // through the public API, so Compose runtime, UI, and foundation travel with this leaf.
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
            // `state` and `isPlaying` are `StateFlow`s and `numberFlow` is a `Flow`.
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            // The Rive runtime for Android ships its own Compose entry point. It stays `implementation`
            // scope so an app resolves it transitively and never compiles against `app.rive` types:
            // the leaf's public surface names only Weft and Compose types, and the dependency policy
            // therefore needs no allowlist entry for it.
            implementation(libs.rive.android)
        }
    }
}
