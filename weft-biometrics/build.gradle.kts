@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.koin")
    id("weft.maven-publish")
}

mavenPublishing {
    coordinates(artifactId = "weft-biometrics")
}

// The published `swiftpm-metadata.json` records where Maven consumers must resolve the Swift
// façade. A local package would pin this machine's absolute `iosInterop/WeftBiometricsKit` path
// into that file, so release builds depend on this repository at its own release tag through the
// thin catalog in the root `Package.swift`. In-repository builds keep using the checked-in package,
// because the release tag they would resolve does not exist until the release is cut.
val weftBiometricsSwiftPackageVersion = providers.gradleProperty("VERSION_NAME").orElse("0.1.0-SNAPSHOT").get()
val weftBiometricsUsesRemoteSwiftPackage = !weftBiometricsSwiftPackageVersion.endsWith("-SNAPSHOT")

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftBiometrics"
            isStatic = true
        }
    }

    swiftPMDependencies {
        // LocalAuthentication and the Keychain are used through a small Objective-C-visible Swift
        // façade, the same direction `weft-billing` uses for StoreKit 2: `SecItem*` takes CF
        // dictionaries and `LAContext` answers through a completion handler, both of which are
        // clearer in Swift than in Kotlin/Native. A released artifact resolves the same sources
        // through the root `Package.swift` catalog at its own release tag.
        if (weftBiometricsUsesRemoteSwiftPackage) {
            swiftPackage(
                url = url("https://github.com/run-spot/Weft.git"),
                version = exact(weftBiometricsSwiftPackageVersion),
                products = listOf(product("WeftBiometricsKit", platforms = setOf(iOS()))),
            )
        } else {
            localSwiftPackage(
                directory = project.layout.projectDirectory.dir("iosInterop/WeftBiometricsKit"),
                products = listOf("WeftBiometricsKit"),
            )
        }
        iosMinimumDeploymentTarget.set("16.1")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.koin.annotations)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.androidx.biometric)
            implementation(libs.kotlinx.coroutines.android)
        }
    }
}
