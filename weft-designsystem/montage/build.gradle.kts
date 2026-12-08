plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.compose")
    id("weft.maven-publish")
    id("weft.koin")
}

mavenPublishing {
    coordinates(artifactId = "weft-designsystem-montage")
}

// The iOS 26 glass material is reached through the checked-in `WeftGlassKit` Swift façade, the same
// direction `weft-live` uses for ActivityKit: `UIGlassEffect` is a UIKit class that does not exist
// before iOS 26, and a Kotlin reference to it is strongly linked, so it would crash the app at
// launch on iOS 16 to 25 even where the glass path never runs. A released artifact resolves the
// same sources through the root `Package.swift` catalog at its own release tag.
val weftGlassKitVersion = providers.gradleProperty("VERSION_NAME").orElse("0.1.0-SNAPSHOT").get()
val weftGlassUsesRemoteSwiftPackage = !weftGlassKitVersion.endsWith("-SNAPSHOT")

kotlin {
    // The design-system leaf ships an app-facing framework like every other Apple-enabled module,
    // so an Xcode integration links one static framework per leaf.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftDesignsystemMontage"
            isStatic = true
        }
    }

    swiftPMDependencies {
        if (weftGlassUsesRemoteSwiftPackage) {
            swiftPackage(
                url = url("https://github.com/run-spot/Weft.git"),
                version = exact(weftGlassKitVersion),
                products = listOf(product("WeftGlassKit", platforms = setOf(iOS()))),
            )
        } else {
            localSwiftPackage(
                directory = project.layout.projectDirectory.dir("iosInterop/WeftGlassKit"),
                products = listOf("WeftGlassKit"),
            )
        }
        iosMinimumDeploymentTarget.set("16.1")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.koin.annotations)
            implementation(libs.koin.core)
            // The only module allowed to depend on the underlying design-system library. It stays
            // implementation scope so an app never compiles against Montage types.
            implementation(libs.montage.kmp)
        }
    }
}
