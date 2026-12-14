allprojects {
    group = providers.gradleProperty("GROUP").get()
    version = providers.gradleProperty("VERSION_NAME").get()
}

val weftLibraryProjects = listOf(
    ":weft-core",
    ":weft-rive",
    ":weft-map:kakaomap",
    ":weft-map:navermap",
    ":weft-designsystem:montage",
    ":weft-designsystem:material3",
    ":weft-designsystem:miuix",
    ":weft-sensor:gps",
    ":weft-game:unity",
    ":weft-game:bevy",
    ":weft-audio:system",
    ":weft-login",
    ":weft-push",
    ":weft-bluetooth",
    ":weft-navigation",
    ":weft-webview",
    ":weft-billing",
    ":weft-ads",
    ":weft-media",
    ":weft-biometrics",
    ":weft-share",
    ":weft-analytics",
)
val weftLiveReleaseEnabled = providers.gradleProperty("weftLiveReleaseEnabled")
    .map(String::toBoolean)
    .orElse(false)
val weftVerificationProjects = weftLibraryProjects + ":weft-live"
val weftReleasePublishTasks = buildList {
    addAll(
        listOf(
            ":weft-core:publishToMavenCentral",
            ":weft-rive:publishToMavenCentral",
            ":weft-map:kakaomap:publishToMavenCentral",
            ":weft-map:navermap:publishToMavenCentral",
            ":weft-designsystem:montage:publishToMavenCentral",
            ":weft-designsystem:material3:publishToMavenCentral",
            ":weft-designsystem:miuix:publishToMavenCentral",
            ":weft-sensor:gps:publishToMavenCentral",
            ":weft-game:unity:publishToMavenCentral",
            ":weft-game:bevy:publishToMavenCentral",
            ":weft-audio:system:publishToMavenCentral",
            ":weft-login:publishToMavenCentral",
            ":weft-push:publishToMavenCentral",
            ":weft-bluetooth:publishToMavenCentral",
            ":weft-navigation:publishToMavenCentral",
            ":weft-webview:publishToMavenCentral",
            ":weft-billing:publishToMavenCentral",
            ":weft-ads:publishToMavenCentral",
            ":weft-media:publishToMavenCentral",
            ":weft-biometrics:publishToMavenCentral",
            ":weft-share:publishToMavenCentral",
            ":weft-analytics:publishToMavenCentral",
            ":weft-gradle-plugin:publishToMavenCentral",
            ":weft-bom:publishToMavenCentral",
        ),
    )
    if (weftLiveReleaseEnabled.get()) add(":weft-live:publishToMavenCentral")
}

tasks.register("verify") {
    group = "verification"
    description = "Checks every published Weft library leaf, plugin, BOM, and publication metadata."

    dependsOn(weftVerificationProjects.map { "$it:check" })
    dependsOn(":weft-bom:check", ":weft-gradle-plugin:check")

    val kmpPublicationChecks = listOf(
        "checkPomFileForKotlinMultiplatformPublication",
        "checkPomFileForAndroidPublication",
        "checkPomFileForIosArm64Publication",
        "checkPomFileForIosSimulatorArm64Publication",
        "checkPomFileForJvmPublication",
        "checkPomFileForWasmJsPublication",
    )
    weftVerificationProjects.forEach { libraryPath ->
        // Target-specific POM checks exist only in modules that declare those targets, so this
        // matching filter remains safe for mobile-only modules.
        // Native cinterop targets can be disabled on hosts without the required toolchain
        // (for example, Kakao's iOS targets on Linux). Depend on the publication checks
        // registered by each leaf instead of resolving absent platform task paths.
        dependsOn(project(libraryPath).tasks.matching { it.name in kmpPublicationChecks })
    }
    dependsOn("verifyWeftBomPublication")
    dependsOn("verifyWeftGradlePluginPublication")
    dependsOn(
        "verifyWeftMapLayout",
        "verifyWeftSensorLayout",
        "verifyWeftGameLayout",
        "verifyWeftAudioLayout",
        "verifyWeftDesignSystemLayout",
        "verifyKakaoMapPublication",
        "verifyNaverMapPublication",
    )
}

tasks.register("verifyWeftAudioLayout") {
    group = "verification"
    description = "Checks that the audio namespace contains only published engine leaves."
    doLast {
        val audioNamespace = project(":weft-audio")
        check(audioNamespace.childProjects.keys == setOf("system")) {
            "Expected :weft-audio:system as the audio leaf, found ${audioNamespace.childProjects.keys}"
        }
        check(audioNamespace.tasks.findByName("check") == null) {
            "The :weft-audio namespace project must not own a check task."
        }
        check(audioNamespace.tasks.names.none { it.startsWith("publish") }) {
            "The :weft-audio namespace project must not publish an artifact."
        }
    }
}

tasks.register("verifyWeftMapLayout") {
    group = "verification"
    description = "Checks that the map namespace contains only published provider leaves."
    doLast {
        val mapNamespace = project(":weft-map")
        check(mapNamespace.childProjects.keys == setOf("kakaomap", "navermap")) {
            "Expected :weft-map:kakaomap and :weft-map:navermap as map leaves, found ${mapNamespace.childProjects.keys}"
        }
        check(mapNamespace.tasks.findByName("check") == null) {
            "The :weft-map namespace project must not own a check task."
        }
        check(mapNamespace.tasks.names.none { it.startsWith("publish") }) {
            "The :weft-map namespace project must not publish an artifact."
        }
    }
}

tasks.register("verifyWeftSensorLayout") {
    group = "verification"
    description = "Checks that the sensor namespace contains only published sensor leaves."
    doLast {
        val sensorNamespace = project(":weft-sensor")
        check(sensorNamespace.childProjects.keys == setOf("gps")) {
            "Expected :weft-sensor:gps as the first sensor leaf, found ${sensorNamespace.childProjects.keys}"
        }
        check(sensorNamespace.tasks.findByName("check") == null) {
            "The :weft-sensor namespace project must not own a check task."
        }
        check(sensorNamespace.tasks.names.none { it.startsWith("publish") }) {
            "The :weft-sensor namespace project must not publish an artifact."
        }
    }
}

tasks.register("verifyWeftGameLayout") {
    group = "verification"
    description = "Checks that the game namespace contains only published engine leaves."
    doLast {
        val gameNamespace = project(":weft-game")
        check(gameNamespace.childProjects.keys == setOf("unity", "bevy")) {
            "Expected :weft-game:unity and :weft-game:bevy as the game leaves, found " +
                "${gameNamespace.childProjects.keys}"
        }
        check(gameNamespace.tasks.findByName("check") == null) {
            "The :weft-game namespace project must not own a check task."
        }
        check(gameNamespace.tasks.names.none { it.startsWith("publish") }) {
            "The :weft-game namespace project must not publish an artifact."
        }
    }
}

tasks.register("verifyWeftDesignSystemLayout") {
    group = "verification"
    description = "Checks that the design-system namespace contains only published design-system leaves."
    doLast {
        val designSystemNamespace = project(":weft-designsystem")
        check(designSystemNamespace.childProjects.keys == setOf("montage", "material3", "miuix")) {
            "Expected :weft-designsystem:montage, :weft-designsystem:material3, and " +
                ":weft-designsystem:miuix as design-system leaves, found " +
                "${designSystemNamespace.childProjects.keys}"
        }
        check(designSystemNamespace.tasks.findByName("check") == null) {
            "The :weft-designsystem namespace project must not own a check task."
        }
        check(designSystemNamespace.tasks.names.none { it.startsWith("publish") }) {
            "The :weft-designsystem namespace project must not publish an artifact."
        }
    }
}

tasks.register("verifyKakaoMapPublication") {
    group = "verification"
    description = "Checks the Android publication POM includes the Kakao Maps SDK dependency."
    dependsOn(":weft-map:kakaomap:generatePomFileForAndroidPublication")

    doLast {
        val pomFile = file("weft-map/kakaomap/build/publications/android/pom-default.xml")
        check(pomFile.isFile) { "Kakao map Android POM was not generated: $pomFile" }

        val document = javax.xml.parsers.DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(pomFile)
        val dependencies = document.getElementsByTagNameNS("*", "dependency")
        val hasKakaoAndroidSdk = (0 until dependencies.length).any { index ->
            val dependency = dependencies.item(index) as org.w3c.dom.Element
            val group = dependency.getElementsByTagNameNS("*", "groupId").item(0)?.textContent
            val artifact = dependency.getElementsByTagNameNS("*", "artifactId").item(0)?.textContent
            group == "com.kakao.maps.open" && artifact == "android"
        }
        check(hasKakaoAndroidSdk) {
            "Kakao map Android POM must declare com.kakao.maps.open:android."
        }
    }
}

tasks.register("verifyNaverMapPublication") {
    group = "verification"
    description = "Checks the Android publication POM includes the Naver Maps SDK dependency."
    dependsOn(":weft-map:navermap:generatePomFileForAndroidPublication")

    doLast {
        val pomFile = file("weft-map/navermap/build/publications/android/pom-default.xml")
        check(pomFile.isFile) { "Naver map Android POM was not generated: $pomFile" }

        val document = javax.xml.parsers.DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(pomFile)
        val dependencies = document.getElementsByTagNameNS("*", "dependency")
        val hasNaverAndroidSdk = (0 until dependencies.length).any { index ->
            val dependency = dependencies.item(index) as org.w3c.dom.Element
            val group = dependency.getElementsByTagNameNS("*", "groupId").item(0)?.textContent
            val artifact = dependency.getElementsByTagNameNS("*", "artifactId").item(0)?.textContent
            group == "com.naver.maps" && artifact == "map-sdk"
        }
        check(hasNaverAndroidSdk) {
            "Naver map Android POM must declare com.naver.maps:map-sdk."
        }
    }
}

tasks.register("verifyWeftBomPublication") {
    group = "verification"
    description = "Checks that the generated Maven BOM aligns all published Weft libraries."
    dependsOn(":weft-bom:generatePomFileForMavenPublication")

    doLast {
        val pomFile = file("weft-bom/build/publications/maven/pom-default.xml")
        check(pomFile.isFile) { "Weft BOM POM was not generated: $pomFile" }

        val document = javax.xml.parsers.DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(pomFile)
        val pom = document.documentElement

        fun directChildText(element: org.w3c.dom.Element, name: String): String? {
            for (index in 0 until element.childNodes.length) {
                val child = element.childNodes.item(index)
                if (child is org.w3c.dom.Element && child.localName == name) return child.textContent
            }
            return null
        }

        val expectedGroup = providers.gradleProperty("GROUP").get()
        // The leaves keep the semantic version; the platform that aligns them carries the calendar version.
        val expectedLibraryVersion = providers.gradleProperty("VERSION_NAME").get()
        val expectedVersion = providers.gradleProperty("BOM_VERSION_NAME")
            .orElse(providers.gradleProperty("VERSION_NAME"))
            .get()
        check(directChildText(pom, "groupId") == expectedGroup) { "Weft BOM groupId must be $expectedGroup" }
        check(directChildText(pom, "artifactId") == "weft-bom") { "Weft BOM artifactId must be weft-bom" }
        check(directChildText(pom, "version") == expectedVersion) { "Weft BOM version must be $expectedVersion" }

        val dependencyManagement = pom.getElementsByTagNameNS("*", "dependencyManagement").item(0) as org.w3c.dom.Element
        val dependencies = dependencyManagement.getElementsByTagNameNS("*", "dependency")
        val actual = (0 until dependencies.length).map { index ->
            val dependency = dependencies.item(index) as org.w3c.dom.Element
            listOf(
                directChildText(dependency, "groupId"),
                directChildText(dependency, "artifactId"),
                directChildText(dependency, "version"),
            ).joinToString(":")
        }
        val expectedArtifacts = buildList {
            addAll(
                listOf(
                    "weft-core",
                    "weft-rive",
                    "weft-kakaomap",
                    "weft-navermap",
                    "weft-designsystem-montage",
                    "weft-designsystem-material3",
                    "weft-designsystem-miuix",
                    "weft-gps",
                    "weft-game-unity",
                    "weft-game-bevy",
                    "weft-audio-system",
                    "weft-login",
                    "weft-push",
                    "weft-bluetooth",
                    "weft-navigation",
                    "weft-webview",
                    "weft-billing",
                    "weft-ads",
                    "weft-media",
                    "weft-biometrics",
                    "weft-share",
                    "weft-analytics",
                ),
            )
            if (weftLiveReleaseEnabled.get()) add("weft-live")
        }
        // Gradle plugins resolve through pluginManagement or the buildscript classpath, not this app-library BOM.
        val expected = expectedArtifacts
            .map { artifact -> "$expectedGroup:$artifact:$expectedLibraryVersion" }
        check(actual.sorted() == expected.sorted()) {
            "Weft BOM constraints differ. Expected $expected but found $actual"
        }
    }
}

tasks.register("verifyWeftGradlePluginPublication") {
    group = "verification"
    description = "Checks the Gradle plugin implementation and marker publication coordinates."
    // java-gradle-plugin creates pluginMaven and the weftVerifyPluginMarkerMaven publication.
    dependsOn(
        ":weft-gradle-plugin:generatePomFileForPluginMavenPublication",
        ":weft-gradle-plugin:generatePomFileForWeftVerifyPluginMarkerMavenPublication",
    )

    doLast {
        val pluginPomFile = file("weft-gradle-plugin/build/publications/pluginMaven/pom-default.xml")
        check(pluginPomFile.isFile) { "Weft Gradle plugin POM was not generated: $pluginPomFile" }
        val markerPomFile =
            file("weft-gradle-plugin/build/publications/weftVerifyPluginMarkerMaven/pom-default.xml")
        check(markerPomFile.isFile) { "Weft Gradle plugin marker POM was not generated: $markerPomFile" }

        val documentBuilderFactory = javax.xml.parsers.DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
        val pluginPom = documentBuilderFactory.newDocumentBuilder().parse(pluginPomFile).documentElement
        val markerPom = documentBuilderFactory.newDocumentBuilder().parse(markerPomFile).documentElement

        fun directChildText(element: org.w3c.dom.Element, name: String): String? {
            for (index in 0 until element.childNodes.length) {
                val child = element.childNodes.item(index)
                if (child is org.w3c.dom.Element && child.localName == name) return child.textContent
            }
            return null
        }

        val expectedVersion = providers.gradleProperty("VERSION_NAME").get()
        check(directChildText(pluginPom, "groupId") == "run.thespot.weft") {
            "Weft Gradle plugin POM groupId must be run.thespot.weft."
        }
        check(directChildText(pluginPom, "artifactId") == "weft-gradle-plugin") {
            "Weft Gradle plugin POM artifactId must be weft-gradle-plugin."
        }
        check(directChildText(pluginPom, "version") == expectedVersion) {
            "Weft Gradle plugin POM version must be $expectedVersion."
        }

        check(directChildText(markerPom, "groupId") == "run.thespot.weft.verify") {
            "Weft Gradle plugin marker POM groupId must be run.thespot.weft.verify."
        }
        check(directChildText(markerPom, "artifactId") == "run.thespot.weft.verify.gradle.plugin") {
            "Weft Gradle plugin marker POM artifactId must be run.thespot.weft.verify.gradle.plugin."
        }
        check(directChildText(markerPom, "version") == expectedVersion) {
            "Weft Gradle plugin marker POM version must be $expectedVersion."
        }

        val dependencies = markerPom.getElementsByTagNameNS("*", "dependency")
        val hasImplementationDependency = (0 until dependencies.length).any { index ->
            val dependency = dependencies.item(index) as org.w3c.dom.Element
            directChildText(dependency, "groupId") == "run.thespot.weft" &&
                directChildText(dependency, "artifactId") == "weft-gradle-plugin" &&
                directChildText(dependency, "version") == expectedVersion
        }
        check(hasImplementationDependency) {
            "Weft Gradle plugin marker POM must depend on run.thespot.weft:weft-gradle-plugin:$expectedVersion."
        }
    }
}

gradle.taskGraph.whenReady {
    val taskPaths = allTasks.map { it.path }.toSet()
    val livePublishRequested = taskPaths.any { it.startsWith(":weft-live:publish") }
    check(!livePublishRequested || weftLiveReleaseEnabled.get()) {
        "Direct :weft-live publication is disabled until weftLiveReleaseEnabled=true."
    }
    if (":verify" in taskPaths) {
        check(":weft-map:check" !in taskPaths) {
            "Root verification must not request the :weft-map namespace check task."
        }
        check(":weft-map:kakaomap:check" in taskPaths) {
            "Root verification must check the :weft-map:kakaomap leaf."
        }
        check(":weft-map:navermap:check" in taskPaths) {
            "Root verification must check the :weft-map:navermap leaf."
        }
        check(":weft-sensor:gps:check" in taskPaths) {
            "Root verification must check the :weft-sensor:gps leaf."
        }
        check(":weft-game:check" !in taskPaths) {
            "Root verification must not request the :weft-game namespace check task."
        }
        check(":weft-game:unity:check" in taskPaths) {
            "Root verification must check the :weft-game:unity leaf."
        }
        check(":weft-game:bevy:check" in taskPaths) {
            "Root verification must check the :weft-game:bevy leaf."
        }
        check(":weft-audio:check" !in taskPaths) {
            "Root verification must not request the :weft-audio namespace check task."
        }
        check(":weft-audio:system:check" in taskPaths) {
            "Root verification must check the :weft-audio:system leaf."
        }
        check(":weft-designsystem:check" !in taskPaths) {
            "Root verification must not request the :weft-designsystem namespace check task."
        }
        listOf("montage", "material3", "miuix").forEach { leaf ->
            check(":weft-designsystem:$leaf:check" in taskPaths) {
                "Root verification must check the :weft-designsystem:$leaf leaf."
            }
        }
        check(":weft-bluetooth:check" in taskPaths) {
            "Root verification must check the :weft-bluetooth leaf."
        }
    }
    if (":publishWeftReleaseToMavenCentral" in taskPaths) {
        check(":weft-map:publishToMavenCentral" !in taskPaths) {
            "Release publication must not publish the :weft-map namespace project."
        }
        check(":weft-map:kakaomap:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-map:kakaomap leaf."
        }
        check(":weft-map:navermap:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-map:navermap leaf."
        }
        check(":weft-sensor:gps:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-sensor:gps leaf."
        }
        check(":weft-game:publishToMavenCentral" !in taskPaths) {
            "Release publication must not publish the :weft-game namespace project."
        }
        check(":weft-game:unity:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-game:unity leaf."
        }
        check(":weft-game:bevy:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-game:bevy leaf."
        }
        check(":weft-audio:publishToMavenCentral" !in taskPaths) {
            "Release publication must not publish the :weft-audio namespace project."
        }
        check(":weft-audio:system:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-audio:system leaf."
        }
        check(":weft-bluetooth:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-bluetooth leaf."
        }
        check(":weft-gradle-plugin:publishToMavenCentral" in taskPaths) {
            "Release publication must publish the :weft-gradle-plugin project."
        }
        check((":weft-live:publishToMavenCentral" in taskPaths) == weftLiveReleaseEnabled.get()) {
            "Coordinated live publication must match weftLiveReleaseEnabled."
        }
        listOf("montage", "material3", "miuix").forEach { leaf ->
            check(":weft-designsystem:$leaf:publishToMavenCentral" in taskPaths) {
                "Release publication must publish the :weft-designsystem:$leaf leaf."
            }
        }
    }
}

tasks.register("publishWeftReleaseToMavenCentral") {
    group = "publishing"
    description = "Publishes the Weft libraries, Gradle plugin, and BOM in one automatic Maven Central release."
    dependsOn(weftReleasePublishTasks)
}
