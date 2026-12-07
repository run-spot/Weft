plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.compose")
}

mavenPublishing {
    coordinates(artifactId = "weft-media")
}

kotlin {
    // The module's manifest contributes the capture FileProvider, and its `FILE_PROVIDER_PATHS`
    // meta-data points at `res/xml/weft_media_file_paths.xml`. The KMP Android library plugin
    // keeps Android resources off by default, so a consumer would otherwise fail to merge the
    // manifest with "resource xml/weft_media_file_paths not found".
    android {
        androidResources.enable = true
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftMedia"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            // `rememberLauncherForActivityResult` and the photo-picker contracts come from
            // activity-compose; `FileProvider` for the camera's capture file comes with it.
            implementation(libs.androidx.activity.compose)
            implementation(libs.kotlinx.coroutines.android)
        }
    }
}
