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
        localSwiftPackage(
            directory = project.layout.projectDirectory.dir("iosInterop/WeftBiometricsKit"),
            products = listOf("WeftBiometricsKit"),
        )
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
