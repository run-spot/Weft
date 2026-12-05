plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.compose")
    id("weft.maven-publish")
    id("weft.koin")
}

mavenPublishing {
    coordinates(artifactId = "weft-game-bevy")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The game contract - the engine interface, controller, state, bridge, and message -
            // lives in :weft-core next to the map and design-system contracts, so an app resolves
            // one game engine the same way it resolves one map provider.
            api(project(":weft-core"))
            api(libs.koin.annotations)
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            // The surface follows the host lifecycle so a backgrounded app stops Bevy frames.
            implementation(libs.lifecycle.runtime.compose)
        }
    }
}

/**
 * Cross-compiles the Rust runtime beside this module and drops the `.so` in
 * `build/rust/jniLibs/arm64-v8a`, where a consuming app can package it.
 *
 * The task is never part of `check`, `build`, or publication: the leaf publishes Kotlin only, and the
 * engine binary belongs to the app exactly like a Unity export does. `runtime/scripts/build-android.sh`
 * exits 0 with a `SKIP` line when the Rust toolchain, `cargo-ndk`, or the Android NDK is missing, so
 * calling this on a machine without them is safe. Pass `-PweftBevyRustRelease=true` for a stripped
 * release build.
 */
val bevyRustJniLibs = layout.buildDirectory.dir("rust/jniLibs")

tasks.register<Exec>("buildBevyRust") {
    group = "build"
    description = "Cross-compiles libweft_bevy_runtime.so for arm64-v8a into build/rust/jniLibs."

    val release = providers.gradleProperty("weftBevyRustRelease").map { it.toBoolean() }.orElse(false)
    val script = layout.projectDirectory.file("runtime/scripts/build-android.sh")
    val output = bevyRustJniLibs.get().asFile

    workingDir = layout.projectDirectory.dir("runtime").asFile
    val arguments = buildList {
        add("bash")
        add(script.asFile.absolutePath)
        if (release.get()) add("--release")
        add(output.absolutePath)
    }
    commandLine(arguments)

    // Bevy compiles for a long time on a laptop, and the script takes care of job limits; a rerun is
    // the caller's decision, so the task never claims to be up to date.
    outputs.upToDateWhen { false }
}
