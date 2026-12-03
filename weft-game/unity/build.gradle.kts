plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.compose")
    id("weft.maven-publish")
    id("weft.koin")
}

mavenPublishing {
    coordinates(artifactId = "weft-game-unity")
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
            // The surface observes the host lifecycle so a paused app stops Unity frames.
            implementation(libs.lifecycle.runtime.compose)
        }
    }
}
