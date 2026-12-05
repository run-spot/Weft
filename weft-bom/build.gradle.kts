plugins {
    `java-platform`
    id("weft.maven-publish")
}

val weftLiveReleaseEnabled = providers.gradleProperty("weftLiveReleaseEnabled")
    .map(String::toBoolean)
    .orElse(false)

dependencies {
    constraints {
        api(project(":weft-core"))
        api(project(":weft-map:kakaomap"))
        api(project(":weft-map:navermap"))
        api(project(":weft-designsystem:montage"))
        api(project(":weft-designsystem:material3"))
        api(project(":weft-designsystem:miuix"))
        api(project(":weft-sensor:gps"))
        api(project(":weft-game:unity"))
        api(project(":weft-game:bevy"))
        api(project(":weft-login"))
        api(project(":weft-push"))
        api(project(":weft-bluetooth"))
        api(project(":weft-navigation"))
        api(project(":weft-webview"))
        if (weftLiveReleaseEnabled.get()) {
            api(project(":weft-live"))
        }
    }
}
