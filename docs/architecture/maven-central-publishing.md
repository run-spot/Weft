# Maven Central Publishing

The coordinated Maven Central release publishes the core and provider Kotlin Multiplatform libraries, `:weft-live`, `:weft-gradle-plugin`, and `:weft-bom`. The live-activity release gate is enabled, so `weft-live` ships in the coordinated release and BOM. The tag-driven workflow below publishes the set after module gates pass.

## Build configuration

- `build-logic` applies one KMP convention to each library and shared Maven publication metadata to all artifacts, including the Gradle plugin.
- `GROUP` is `run.thespot.weft`; `VERSION_NAME` defaults to `0.1.0-SNAPSHOT` and is what a release tag supplies to every library.
- The core and provider KMP leaves publish `weft-core`, `weft-kakaomap`, `weft-navermap`, `weft-gps`, `weft-game-unity`, `weft-game-bevy`, `weft-audio-system`, `weft-login`, `weft-push`, `weft-bluetooth`, and `weft-navigation`, with Android and iOS target publications. `:weft-map`, `:weft-sensor`, `:weft-game`, and `:weft-audio` are namespace parents; `:weft-map:kakaomap`, `:weft-map:navermap`, `:weft-sensor:gps`, `:weft-game:unity`, `:weft-game:bevy`, and `:weft-audio:system` own their capability artifacts. The Bevy POM declares no Rust or NDK dependency, because the app cross-compiles and packages the engine binary. `:weft-live` is also verified and published in the coordinated release.
- `:weft-bom` publishes `weft-bom`, a Maven BOM that constrains the leaves and `weft-live` (while `weftLiveReleaseEnabled=true`) to the release's `VERSION_NAME`.
- The Gradle plugin implementation is `run.thespot.weft:weft-gradle-plugin:<version>`. Its plugin marker is `run.thespot.weft.verify:run.thespot.weft.verify.gradle.plugin:<version>` and advertises plugin id `run.thespot.weft.verify`.
- The Gradle plugin is not a BOM constraint. Gradle resolves it through `pluginManagement` or the buildscript classpath; the BOM aligns application library dependencies.
- The Naver leaf resolves `com.naver.maps:map-sdk:3.24.1` from `https://repository.map.naver.com/archive/maven`; its iOS SwiftPM dependency is `NMapsMap` 3.24.1 and its KMP framework is dynamic.
- POM metadata includes the Apache-2.0 license, Weft maintainer identity, and GitHub SCM coordinates.
- `publishToMavenCentral(automaticRelease = true)` releases each validated deployment to Maven Central without a manual Publish step in Central Portal. The release workflow below is the only intended caller of the coordinated publication task.

The build uses the Vanniktech Maven Publish Gradle plugin, which is a community plugin and is also used by Kotlin's current Multiplatform Maven Central tutorial. Sonatype does not provide an official Gradle publishing plugin.

## Versioning

Weft splits the two versions the way Compose does:

- **Libraries — semantic version.** `weft-core`, the provider leaves, `weft-live`, and `weft-gradle-plugin` take `VERSION_NAME`, which the release tag supplies (`0.4.0`, `0.5.0`, `1.0.0`). `gradle.properties` keeps the development default `0.1.0-SNAPSHOT`.
- **Platform — calendar version.** `run.thespot.weft:weft-bom` takes `BOM_VERSION_NAME` from `gradle.properties` (`2026.12.13`), so the platform reads as the month it shipped. The BOM's `dependencyManagement` still constrains every leaf to the release's `VERSION_NAME`.

An application imports the calendar-versioned platform and omits versions on the artifacts, so a release changes the BOM version and every leaf it aligns:

~~~kotlin
dependencies {
    implementation(platform("run.thespot.weft:weft-bom:2026.12.13"))
    implementation("run.thespot.weft:weft-core")
    implementation("run.thespot.weft:weft-kakaomap")
}
~~~

Bump `BOM_VERSION_NAME` in `gradle.properties` in the commit a release is tagged from; the publish workflow reads it from that file and passes it to Gradle as `-PBOM_VERSION_NAME`, and fails when the value is not `MAJOR.MINOR.PATCH`. `verifyWeftBomPublication` then checks both halves of the split: the POM's own version is `BOM_VERSION_NAME` and every constraint is `VERSION_NAME`.

The `run.thespot` namespace was verified before the first release. Continue publishing the established `run.thespot.weft` coordinates; do not work around a namespace or credential issue by publishing under a personal account.

The checked-in developer email is a reserved `.invalid` address for local POM validation. Set the repository Actions variable `WEFT_DEVELOPER_EMAIL` to a public maintainer contact before publishing. The release workflow fails when this value is missing and writes it into the publication POM.

## Local checks

~~~bash
./gradlew verify
./gradlew :weft-core:checkPomFileForKotlinMultiplatformPublication
./gradlew :weft-map:kakaomap:checkPomFileForKotlinMultiplatformPublication
./gradlew :weft-map:kakaomap:checkPomFileForAndroidPublication
./gradlew :weft-map:navermap:check
./gradlew :weft-map:navermap:checkPomFileForKotlinMultiplatformPublication
./gradlew :weft-map:navermap:checkPomFileForAndroidPublication
./gradlew :weft-sensor:gps:check
./gradlew :weft-sensor:gps:checkPomFileForKotlinMultiplatformPublication
./gradlew :weft-bluetooth:check
./gradlew :weft-bluetooth:checkPomFileForKotlinMultiplatformPublication
./gradlew verifyKakaoMapPublication
./gradlew verifyNaverMapPublication
./gradlew verifyWeftGradlePluginPublication
./gradlew :weft-map:kakaomap:publishToMavenLocal
./gradlew :weft-map:navermap:publishToMavenLocal
./gradlew :weft-gradle-plugin:publishToMavenLocal
./gradlew :weft-bom:generatePomFileForMavenPublication
./gradlew :weft-bom:publishToMavenLocal
# Rehearse the release split: libraries 0.4.0, platform 2026.12.0.
./gradlew -PVERSION_NAME=0.4.0 -PBOM_VERSION_NAME=2026.12.0 verifyWeftBomPublication :weft-bom:publishToMavenLocal
~~~

Repeat the module-specific KMP POM and Maven Local checks for `:weft-login`, `:weft-push`, and `:weft-bluetooth`. The GPS API uses platform location frameworks, and the Bluetooth API uses platform BLE frameworks; neither has a vendor repository requirement. To run the separate Kakao consumer fixture, publish the required artifacts locally first:

~~~bash
./gradlew :weft-core:publishToMavenLocal :weft-map:kakaomap:publishToMavenLocal :weft-bom:publishToMavenLocal
./gradlew -p harness/fixtures/weft-kakaomap-consumer -PVERSION_NAME=0.1.0-SNAPSHOT compileDebugJavaWithJavac
./gradlew -p harness/fixtures/weft-kakaomap-consumer -PVERSION_NAME=0.1.0-SNAPSHOT dependencies --configuration debugRuntimeClasspath
~~~

The fixture's `settings.gradle.kts` configures `mavenLocal()`, Google's Maven repository, Maven Central, and Kakao's Maven repository (`https://devrepo.kakao.com/nexus/repository/kakaomap-releases/`). That vendor repository is required to resolve the Kakao Android SDK dependency from the `weft-kakaomap` publication. A separate Naver Android consumer must likewise configure `https://repository.map.naver.com/archive/maven`, resolve `weft-navermap` through the BOM, and prove that `com.naver.maps:map-sdk:3.24.1` is present. The Naver iOS consumer gate must link the generated dynamic `WeftNaverMap` framework together with the official dynamic `NMapsMap` XCFramework. `publishToMavenLocal` is local-only and does not upload anything to Maven Central.

Gradle consumers import the BOM and omit the versions on selected artifacts:

~~~kotlin
dependencies {
    implementation(platform("run.thespot.weft:weft-bom:2026.12.13"))
    implementation("run.thespot.weft:weft-core")
    implementation("run.thespot.weft:weft-kakaomap")
    implementation("run.thespot.weft:weft-gps")
    implementation("run.thespot.weft:weft-login")
    implementation("run.thespot.weft:weft-bluetooth")
}
~~~

Applications choose one map provider per runtime. A Naver Android consumer selects the Naver leaf explicitly:

~~~kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://repository.map.naver.com/archive/maven")
    }
}

dependencies {
    implementation(platform("run.thespot.weft:weft-bom:2026.12.13"))
    implementation("run.thespot.weft:weft-navermap")
}
~~~

## Release workflow

The libraries, Gradle plugin, and BOM are published together by `.github/workflows/publish.yml`, which runs on a version tag push instead of a GitHub release. Push a tag such as `0.4.0` or `weft-v0.4.0`: both patterns trigger the workflow, which removes the optional `weft-v` prefix, rejects a tag that is not `MAJOR.MINOR.PATCH`, overrides `VERSION_NAME`, reads `BOM_VERSION_NAME` from `gradle.properties`, and publishes `:weft-core`, `:weft-map:kakaomap`, `:weft-map:navermap`, `:weft-designsystem:montage`, `:weft-designsystem:material3`, `:weft-designsystem:miuix`, `:weft-sensor:gps`, `:weft-game:unity`, `:weft-game:bevy`, `:weft-audio:system`, `:weft-login`, `:weft-push`, `:weft-bluetooth`, `:weft-navigation`, `:weft-webview`, `:weft-billing`, `:weft-ads`, `:weft-media`, `:weft-biometrics`, `:weft-share`, `:weft-analytics`, `:weft-live`, `:weft-gradle-plugin`, and `:weft-bom` through `publishWeftReleaseToMavenCentral --no-configuration-cache`. Because the convention enables automatic release, the single Central Portal deployment is validated and published without any manual step, and the job waits for the deployment to reach `PUBLISHED`.

The release is blocked until all selected libraries have completed their module milestones, the namespace is verified, all coordinates and POMs are reviewed, and a consumer build passes. Maven Central components are immutable after publication, so a version can be published only once and a failed release needs a new tag.

The root `verify` task always checks `:weft-live` and its four target POMs. The checked-in
`weftLiveReleaseEnabled=true` property includes it in the BOM and coordinated release, and the
publish workflow forwards that property explicitly. Direct live publication remains guarded by the
same property during task-graph validation.

## Required GitHub Actions configuration

Configure these repository or environment values before using the release workflow:

- `MAVEN_CENTRAL_USERNAME`: Central Portal user token username.
- `MAVEN_CENTRAL_PASSWORD`: Central Portal user token password.
- `SIGNING_IN_MEMORY_KEY`: ASCII-armored GPG private key used to sign all publications.
- `SIGNING_IN_MEMORY_KEY_PASSWORD`: passphrase for the private key.
- `WEFT_DEVELOPER_EMAIL`: repository Actions variable containing the public maintainer contact included in the publication POM.

The workflow maps them to Gradle project properties using `ORG_GRADLE_PROJECT_...`. Upload the public signing key to a supported key server as required by Central Portal. Never store the private key or Central credentials in the repository.

## References

- [Kotlin Multiplatform Maven Central tutorial](https://kotlinlang.org/docs/multiplatform/multiplatform-publish-libraries-to-maven.html)
- [Central Portal namespace registration](https://central.sonatype.org/register/namespace/)
- [Central Portal Gradle publishing options](https://central.sonatype.org/publish/publish-portal-gradle/)
- [Gradle Java Platform plugin](https://docs.gradle.org/current/userguide/java_platform_plugin.html)
- [Vanniktech Gradle Maven Publish Plugin](https://github.com/vanniktech/gradle-maven-publish-plugin)
