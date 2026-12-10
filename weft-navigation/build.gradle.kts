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
            // `LocalWeftBarLeavingScene` is the one value this module hands a leaf: the bar a screen
            // draws is the design system's contract, so its scene state lives with it rather than in
            // navigation. (Spike scope: the local could move to a shared module instead.)
            api(project(":weft-core"))
            api(libs.jetbrains.navigation3.ui)
            api(libs.jetbrains.navigation3.runtime)
            api(libs.jetbrains.lifecycle.viewmodel.navigation3)
            api(libs.jetbrains.navigationevent.compose)
            api(libs.androidx.savedstate)
            api(libs.compose.animation)
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.kotlinx.serialization.json)
            // `backStack` and `attached` expose `StateFlow` in the public API, and `awaitAttached`
            // is a suspend function, so coroutines is part of the published contract.
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

mavenPublishing {
    coordinates(artifactId = "weft-navigation")
}
