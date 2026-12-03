plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.compose")
    id("weft.maven-publish")
    id("weft.koin")
}

mavenPublishing {
    coordinates(artifactId = "weft-designsystem-material3")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.koin.annotations)
            implementation(libs.koin.core)
            // The only module allowed to depend on the underlying design-system library. Compose
            // Material 3 stays implementation scope so an app never compiles against it.
            implementation(libs.compose.material3)
        }
    }
}
