pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    repositories {
        google()
        mavenCentral()
        maven("https://devrepo.kakao.com/nexus/repository/kakaomap-releases/")
        // The NAVER Map SDK is not on Maven Central; the demo resolves weft-navermap from source.
        maven("https://repository.map.naver.com/archive/maven")
    }

    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "weft-demo"

// The demo shell and one module per capability: :demo-core holds the WeftDemoEntry contract and the
// app-level state, each :feature-* module owns its demo screen and its own Koin module, and
// :composeApp collects the registrations with getAll<WeftDemoEntry>().
include(":demo-core")
include(
    ":feature-designsystem",
    ":feature-webview",
    ":feature-map",
    ":feature-navigation",
    ":feature-sensors",
    ":feature-push",
    ":feature-platform",
    ":feature-game-bevy",
    ":feature-ads",
    ":feature-billing",
    ":feature-media",
    ":feature-biometrics",
)
include(":composeApp", ":androidApp", ":iosApp")

includeBuild("..") {
    dependencySubstitution {
        substitute(module("run.thespot.weft:weft-core")).using(project(":weft-core"))
        substitute(module("run.thespot.weft:weft-designsystem-montage")).using(project(":weft-designsystem:montage"))
        substitute(module("run.thespot.weft:weft-designsystem-material3")).using(project(":weft-designsystem:material3"))
        substitute(module("run.thespot.weft:weft-designsystem-miuix")).using(project(":weft-designsystem:miuix"))
        substitute(module("run.thespot.weft:weft-kakaomap")).using(project(":weft-map:kakaomap"))
        substitute(module("run.thespot.weft:weft-navermap")).using(project(":weft-map:navermap"))
        substitute(module("run.thespot.weft:weft-login")).using(project(":weft-login"))
        substitute(module("run.thespot.weft:weft-push")).using(project(":weft-push"))
        substitute(module("run.thespot.weft:weft-navigation")).using(project(":weft-navigation"))
        substitute(module("run.thespot.weft:weft-webview")).using(project(":weft-webview"))
        substitute(module("run.thespot.weft:weft-gps")).using(project(":weft-sensor:gps"))
        substitute(module("run.thespot.weft:weft-bluetooth")).using(project(":weft-bluetooth"))
        substitute(module("run.thespot.weft:weft-live")).using(project(":weft-live"))
        substitute(module("run.thespot.weft:weft-game-unity")).using(project(":weft-game:unity"))
        substitute(module("run.thespot.weft:weft-game-bevy")).using(project(":weft-game:bevy"))
        substitute(module("run.thespot.weft:weft-ads")).using(project(":weft-ads"))
        substitute(module("run.thespot.weft:weft-billing")).using(project(":weft-billing"))
        substitute(module("run.thespot.weft:weft-media")).using(project(":weft-media"))
        substitute(module("run.thespot.weft:weft-biometrics")).using(project(":weft-biometrics"))
    }
}
