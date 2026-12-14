plugins {
    `java-platform`
    id("weft.maven-publish")
}

// The platform ships on a calendar version (2026.12.0) while every leaf it aligns keeps the semantic
// version (0.4.0), the same split Compose uses for compose-bom. VERSION_NAME still sets the leaf
// versions, so the constraints written into the POM point at the release the tag publishes.
val bomVersion = providers.gradleProperty("BOM_VERSION_NAME")
    .orElse(providers.gradleProperty("VERSION_NAME"))
    .get()

version = bomVersion

mavenPublishing {
    // The publication carries its own coordinates so the calendar version reaches the POM even though
    // the shared convention plugin was applied before this build script set the project version.
    coordinates(artifactId = "weft-bom", version = bomVersion)
}

val weftLiveReleaseEnabled = providers.gradleProperty("weftLiveReleaseEnabled")
    .map(String::toBoolean)
    .orElse(false)

dependencies {
    constraints {
        api(project(":weft-core"))
        api(project(":weft-rive"))
        api(project(":weft-map:kakaomap"))
        api(project(":weft-map:navermap"))
        api(project(":weft-designsystem:montage"))
        api(project(":weft-designsystem:material3"))
        api(project(":weft-designsystem:miuix"))
        api(project(":weft-sensor:gps"))
        api(project(":weft-game:unity"))
        api(project(":weft-game:bevy"))
        api(project(":weft-audio:system"))
        api(project(":weft-login"))
        api(project(":weft-push"))
        api(project(":weft-bluetooth"))
        api(project(":weft-navigation"))
        api(project(":weft-webview"))
        api(project(":weft-billing"))
        api(project(":weft-ads"))
        api(project(":weft-media"))
        api(project(":weft-biometrics"))
        api(project(":weft-share"))
        api(project(":weft-analytics"))
        if (weftLiveReleaseEnabled.get()) {
            api(project(":weft-live"))
        }
    }
}
