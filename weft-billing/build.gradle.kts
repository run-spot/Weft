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

// The published `swiftpm-metadata.json` records where Maven consumers must resolve the Swift
// façade. A local package would pin this machine's absolute `iosInterop/WeftBillingKit` path into
// that file, so release builds depend on this repository at their own release tag through the thin
// catalog in the root `Package.swift`. In-repository builds keep using the checked-in package,
// because the release tag they would resolve does not exist until the release is cut.
val weftBillingSwiftPackageVersion = providers.gradleProperty("VERSION_NAME").orElse("0.1.0-SNAPSHOT").get()
val weftBillingUsesRemoteSwiftPackage = !weftBillingSwiftPackageVersion.endsWith("-SNAPSHOT")

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftBilling"
            isStatic = true
        }
    }

    swiftPMDependencies {
        // StoreKit 2 is Swift-only, so the IAP surface imports the `WeftBillingKit` façade. A
        // released artifact resolves the same sources through the root `Package.swift` catalog at
        // its own release tag, exactly as `weft-live` resolves `WeftLiveKit`; that tag does not
        // exist before the release, so in-repository builds use the local package.
        if (weftBillingUsesRemoteSwiftPackage) {
            swiftPackage(
                url = url("https://github.com/run-spot/Weft.git"),
                version = exact(weftBillingSwiftPackageVersion),
                products = listOf(product("WeftBillingKit", platforms = setOf(iOS()))),
            )
        } else {
            localSwiftPackage(
                directory = project.layout.projectDirectory.dir("iosInterop/WeftBillingKit"),
                products = listOf("WeftBillingKit"),
            )
        }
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
