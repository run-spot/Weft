pluginManagement {
    includeBuild("build-logic")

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
        maven("https://repository.map.naver.com/archive/maven")
    }
}

rootProject.name = "Weft"

include(":weft-core", ":weft-rive", ":weft-login", ":weft-push", ":weft-bluetooth", ":weft-navigation", ":weft-live", ":weft-webview", ":weft-billing", ":weft-ads", ":weft-media", ":weft-biometrics", ":weft-share", ":weft-analytics", ":weft-bom", ":weft-gradle-plugin")
include(":weft-map:kakaomap")
include(":weft-map:navermap")
include(":weft-designsystem:montage")
include(":weft-designsystem:material3")
include(":weft-designsystem:miuix")
include(":weft-sensor:gps")
include(":weft-game:unity", ":weft-game:bevy")
include(":weft-audio:system")
