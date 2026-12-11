plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `LocalWeft`, `WeftApp`, and the provider-neutral map contract expose Compose
            // runtime, UI, and foundation types, so consumers receive those public dependencies
            // through this module. Vendor SDKs and platform framework types stay out of commonMain.
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
            // `WeftBottomSheet` keeps a sheet's saveable state in a `SaveableStateHolder` so closing and
            // reopening the same sheet (or swapping between sheets) restores what the reader entered.
            api(libs.compose.runtime.saveable)
            // The snackbar host retires a message after its duration, so the contract reaches
            // kotlinx.coroutines.delay through a LaunchedEffect. The game controller publishes its
            // lifecycle as a `StateFlow` and its bridge messages as a `Flow`, so the coroutines
            // types are part of the public API rather than an internal detail.
            api(libs.kotlinx.coroutines.core)
            // The game surface ships a design-time placeholder; the annotation is the only tooling
            // type the module needs, so consumers do not inherit a preview runtime.
            implementation(libs.compose.ui.tooling.preview)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
