plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.compose")
    id("weft.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.jetbrains.navigation3.ui)
            api(libs.jetbrains.navigation3.runtime)
            api(libs.jetbrains.lifecycle.viewmodel.navigation3)
            api(libs.jetbrains.navigationevent.compose)
            api(libs.androidx.savedstate)
            api(libs.compose.animation)
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.kotlinx.serialization.json)
        }
    }
}

mavenPublishing {
    coordinates(artifactId = "weft-navigation")
}
