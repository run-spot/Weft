plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.compose")
}

mavenPublishing {
    coordinates(artifactId = "weft-share")
}

kotlin {
    // The module's manifest contributes the share FileProvider, and its `FILE_PROVIDER_PATHS`
    // meta-data points at `res/xml/weft_share_file_paths.xml`. The KMP Android library plugin
    // keeps Android resources off by default, so a consumer would otherwise fail to merge the
    // manifest with "resource xml/weft_share_file_paths not found".
    android {
        androidResources.enable = true
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftShare"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            // The deep-link bridge exposes `NavKey` in its public API, so navigation is an `api`
            // dependency; the launcher exposes `StateFlow` and a `suspend` guard, so coroutines is
            // too. Compose runtime supplies the screen-scoped launcher and the handler lifetime.
            api(project(":weft-core"))
            api(project(":weft-navigation"))
            api(libs.compose.runtime)
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            // `rememberLauncherForActivityResult`, `ComponentActivity`, and `androidx.core`'s
            // `FileProvider` all arrive with activity-compose, and `LocalContext` with compose ui.
            implementation(libs.androidx.activity.compose)
            implementation(libs.compose.ui)
            implementation(libs.kotlinx.coroutines.android)
        }
    }
}
