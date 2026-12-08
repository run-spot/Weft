@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.compose")
    id("weft.koin")
}

mavenPublishing {
    coordinates(artifactId = "weft-analytics")
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftAnalytics"
            isStatic = true
        }
    }

    swiftPMDependencies {
        discoverClangModulesImplicitly = true
        swiftPackage(
            url = url("https://github.com/firebase/firebase-ios-sdk.git"),
            // The same Firebase release `:weft-push` pins, so one app links one Firebase version.
            version = exact("13.2.0"),
            products = listOf(
                product("FirebaseCore", platforms = setOf(iOS())),
                product("FirebaseAnalytics", platforms = setOf(iOS())),
            ),
        )
        iosMinimumDeploymentTarget.set("15.0")
    }

    sourceSets {
        commonMain.dependencies {
            // `NavKey` and `WeftNavController` appear in the screen tracker, `StateFlow` and `Flow`
            // in the plugin contract, and Compose runtime gives `WeftTrackScreen` its lifetime.
            api(project(":weft-core"))
            api(project(":weft-navigation"))
            api(libs.compose.runtime)
            api(libs.kotlinx.coroutines.core)
            api(libs.koin.annotations)
            implementation(libs.koin.core)
            // The Web `gtag` bridge hands parameters over as one JSON string.
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.firebase.analytics)
            implementation(libs.firebase.crashlytics)
        }
    }
}
