plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.koin")
}

// The published `swiftpm-metadata.json` records where Maven consumers must resolve the Swift
// façade. A local package would pin this machine's absolute `iosInterop/WeftLiveKit` path into
// that file, so release builds depend on this repository at their own release tag through the thin
// catalog in the root `Package.swift`. In-repository builds keep using the checked-in package,
// because the release tag they would resolve does not exist until the release is cut.
val weftLiveSwiftPackageVersion = providers.gradleProperty("VERSION_NAME").orElse("0.1.0-SNAPSHOT").get()
val weftLiveUsesRemoteSwiftPackage = !weftLiveSwiftPackageVersion.endsWith("-SNAPSHOT")

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftLive"
            isStatic = true
        }
    }

    swiftPMDependencies {
        if (weftLiveUsesRemoteSwiftPackage) {
            swiftPackage(
                url = url("https://github.com/run-spot/Weft.git"),
                version = exact(weftLiveSwiftPackageVersion),
                products = listOf(product("WeftLiveKit", platforms = setOf(iOS()))),
            )
        } else {
            localSwiftPackage(
                directory = project.layout.projectDirectory.dir("iosInterop/WeftLiveKit"),
                products = listOf("WeftLiveKit"),
            )
        }
        iosMinimumDeploymentTarget.set("16.1")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.koin.annotations)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.koin.core)
        }
    }
}
