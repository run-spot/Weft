plugins {
    id("weft.kmp-library")
    id("weft.kmp-desktop")
    id("weft.maven-publish")
    id("weft.compose")
}

mavenPublishing {
    coordinates(artifactId = "weft-ads")
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeftAds"
            isStatic = true
        }
    }

    swiftPMDependencies {
        discoverClangModulesImplicitly = true
        swiftPackage(
            url = url("https://github.com/googleads/swift-package-manager-google-mobile-ads.git"),
            version = exact("13.13.0"),
            products = listOf(product("GoogleMobileAds", platforms = setOf(iOS()))),
        )
        iosMinimumDeploymentTarget.set("15.0")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":weft-core"))
            api(libs.compose.runtime)
            api(libs.compose.ui)
            api(libs.compose.foundation)
            api(libs.kotlinx.coroutines.core)
            // `@Preview` on the shared banner keeps the ad surface inspectable without a provider.
            implementation(libs.compose.ui.tooling.preview)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.play.services.ads)
            implementation(libs.kotlinx.coroutines.android)
        }
    }
}
