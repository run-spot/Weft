import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    android {
        namespace = "run.thespot.weft.demo.feature.sensors"
        compileSdk = 37
        // Montage, the default demo design system, declares Android minSdk 26.
        minSdk = 26

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.configureEach {
            freeCompilerArgs += "-Xoverride-konan-properties=minVersion.ios=13.0"
        }
    }

    sourceSets {
        commonMain.dependencies {
            // The demo contract, Weft components, navigation routes, and Koin annotations all come
            // from :demo-core, so a feature module names only the capabilities it demonstrates.
            api(project(":demo-core"))
            implementation("run.thespot.weft:weft-gps:0.1.0-SNAPSHOT")
            implementation("run.thespot.weft:weft-bluetooth:0.1.0-SNAPSHOT")
        }
        androidMain.dependencies {
            // The demo asks for the runtime permissions itself; the leaves only check the grant.
            implementation(libs.androidx.activity.compose)
            implementation(libs.lifecycle.runtime.compose)
        }
    }
}
