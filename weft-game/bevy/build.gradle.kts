import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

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
 * Binds the C ABI of `runtime/include/weft_bevy_ios.h` for both iOS targets.
 *
 * The bindings carry no link dependency: `runtime/weft_bevy_ios.def` declares no `staticLibraries`,
 * so compiling and publishing this leaf never needs a Rust toolchain, exactly like the Android side,
 * where the leaf declares JNI entry points and the app packages the `.so`. An app that hosts the
 * game builds the xcframework with [buildBevyRustIos] and links it into its own target; one that
 * links nothing fails at its own link step, naming `weft_bevy_ios_create`.
 */
kotlin.targets.withType<KotlinNativeTarget>().matching { it.name.startsWith("ios") }.configureEach {
    compilations.getByName("main").cinterops.create("weftBevyIosRuntime") {
        defFile(file("runtime/weft_bevy_ios.def"))
        includeDirs(file("runtime/include"))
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

/**
 * Cross-compiles `weft_bevy_runtime.xcframework` (device and Apple Silicon simulator slices) into
 * `build/rust/ios`, where an app's Xcode project can link it.
 *
 * Like [buildBevyRust], the task is never part of `check`, `build`, or publication: iOS has no
 * dynamic libraries an app permissibly ships, so the engine binary belongs to the app exactly like
 * the Android `.so` does. `runtime/scripts/build-ios.sh` exits 0 with a `SKIP` line when it is not
 * running on macOS or when the Rust targets or Xcode are missing, so calling this elsewhere is safe.
 * Pass `-PweftBevyRustRelease=true` for a stripped release build.
 */
val bevyRustIosFramework = layout.buildDirectory.dir("rust/ios")

tasks.register<Exec>("buildBevyRustIos") {
    group = "build"
    description = "Cross-compiles weft_bevy_runtime.xcframework for iOS into build/rust/ios."

    val release = providers.gradleProperty("weftBevyRustRelease").map { it.toBoolean() }.orElse(false)
    val script = layout.projectDirectory.file("runtime/scripts/build-ios.sh")
    val output = bevyRustIosFramework.get().asFile

    workingDir = layout.projectDirectory.dir("runtime").asFile
    val arguments = buildList {
        add("bash")
        add(script.asFile.absolutePath)
        if (release.get()) add("--release")
        add(output.absolutePath)
    }
    commandLine(arguments)

    outputs.upToDateWhen { false }
}
