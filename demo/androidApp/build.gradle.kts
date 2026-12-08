plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The Bevy engine binary belongs to the app, exactly like a Unity export: the library leaf ships
// none, so this build cross-compiles it from the crate beside the leaf and packages the result.
// `build-android.sh` prints SKIP and exits 0 when Rust, cargo-ndk, or an Android NDK is missing, so
// a plain assemble keeps working on a machine that cannot build the runtime.
val bevyJniLibs = file("../../weft-game/bevy/build/rust/jniLibs")

val buildBevyRuntime = tasks.register<Exec>("buildBevyRuntime") {
    group = "build"
    description = "Cross-compiles libweft_bevy_runtime.so for arm64-v8a, or SKIPs without a Rust toolchain."
    workingDir = file("../../weft-game/bevy/runtime")
    commandLine("bash", "scripts/build-android.sh", bevyJniLibs.absolutePath)
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(buildBevyRuntime)
}

android {
    namespace = "run.thespot.weft.demo.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "run.thespot.weft.demo.android"
        // Montage, the default demo design system, declares Android minSdk 26.
        minSdk = 26
        targetSdk = 37
        versionCode = 44
        // The demo APK ships with the library release it exercises.
        versionName = "0.4.4"

        ndk {
            // The only native library here is the Bevy runtime, and it is built for arm64.
            abiFilters += "arm64-v8a"
        }

        // Google's published sample AdMob application ID. A real app replaces it with its own:
        // the Play-services Ads SDK reads it from this meta-data and crashes on startup without it.
        manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
    }

    sourceSets["main"].jniLibs.srcDir(bevyJniLibs)

    packaging {
        jniLibs {
            // System.loadLibrary reads the .so straight out of the APK; the default (uncompressed,
            // page-aligned) packaging is what Android 15+ wants for 16 KB pages.
            useLegacyPackaging = false
        }
    }
}

dependencies {
    implementation(project(":composeApp"))
    // The activity initializes the adapters it installs: the two sensors and the notification
    // service that presents local push notifications.
    implementation("run.thespot.weft:weft-ads:0.1.0-SNAPSHOT")
    implementation("run.thespot.weft:weft-billing:0.1.0-SNAPSHOT")
    // The Activity initializes the biometric runtime and attaches itself for the prompt.
    implementation("run.thespot.weft:weft-biometrics:0.1.0-SNAPSHOT")
    implementation("run.thespot.weft:weft-gps:0.1.0-SNAPSHOT")
    implementation("run.thespot.weft:weft-bluetooth:0.1.0-SNAPSHOT")
    implementation("run.thespot.weft:weft-push:0.1.0-SNAPSHOT")
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    // Fragments are not used by the demo itself: BiometricPrompt requires a FragmentActivity host.
    implementation(libs.androidx.fragment)
}
