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

        wasmJsMain.dependencies {
            // Montage reads its Pretendard fonts and its vector icons through Compose Resources, and
            // the reader it brings in (montage-kmp 0.0.13 is built against Compose 1.10) copies the
            // fetched bytes with a `@JsFun` body that says `wasmExports.memory.buffer`. Kotlin 2.5.0
            // no longer defines that identifier in the generated JS glue, so every resource read
            // threw `kotlin.js.JsException: wasmExports is not defined` and took the whole
            // composition down with it: a Web app that rendered any Montage screen showed an empty
            // page. Compose Resources 1.12 reads through `fetch`/`arrayBuffer` and copies inside the
            // Kotlin/Wasm runtime, so it works against this toolchain, and the version is the one the
            // rest of Weft compiles against. Declaring it here (not only in the app) makes the higher
            // version win Gradle's conflict resolution for every consumer of this leaf.
            // `scripts/check_wasm_resource_reader.py` fails the build if this declaration is removed.
            implementation(libs.compose.components.resources)
        }
    }
}
