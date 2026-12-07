@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.compose")
    id("weft.maven-publish")
}

mavenPublishing {
    coordinates(artifactId = "weft-billing")
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftBilling"
            isStatic = true
        }
    }

    swiftPMDependencies {
        // StoreKit 2 is Swift-only, so the IAP surface imports the checked-in `WeftBillingKit`
        // façade. A released artifact resolves the same sources through the root `Package.swift`
        // catalog at its own release tag, exactly as `weft-live` resolves `WeftLiveKit`; that tag
        // does not exist before the release, so in-repository builds always use the local package.
        localSwiftPackage(
            directory = project.layout.projectDirectory.dir("iosInterop/WeftBillingKit"),
            products = listOf("WeftBillingKit"),
        )
        iosMinimumDeploymentTarget.set("16.1")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
            api(libs.kotlinx.coroutines.core)
            // `WeftPurchaseButton` keeps a preview so the money surface is inspectable without a
            // store, the same rule `weft-ads` follows for its banner.
            implementation(libs.compose.ui.tooling.preview)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.billing.client)
            implementation(libs.kotlinx.coroutines.android)
        }
    }
}
