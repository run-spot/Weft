plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.koin")
}

mavenPublishing {
    coordinates(artifactId = "weft-audio-system")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.koin.annotations)
            implementation(libs.koin.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.lifecycle.runtime.compose)
        }
    }
}
