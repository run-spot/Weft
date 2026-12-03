plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.compose")
    id("weft.maven-publish")
    id("weft.koin")
}

mavenPublishing {
    coordinates(artifactId = "weft-designsystem-montage")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.koin.annotations)
            implementation(libs.koin.core)
            // The only module allowed to depend on the underlying design-system library. It stays
            // implementation scope so an app never compiles against Montage types.
            implementation(libs.montage.kmp)
        }
    }
}
