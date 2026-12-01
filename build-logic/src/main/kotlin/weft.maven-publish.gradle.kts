plugins {
    id("com.vanniktech.maven.publish")
}

val capabilityName = project.name.removePrefix("weft-")
val isGradlePlugin = plugins.hasPlugin("java-gradle-plugin")
val componentName = when {
    project.name == "weft-bom" -> "BOM"
    isGradlePlugin -> "Gradle Plugin"
    else -> capabilityName.replaceFirstChar { it.uppercase() }
}

mavenPublishing {
    // The release workflow publishes from an immutable version tag, so Central Portal must
    // release the validated deployment without a manual Publish step.
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()
    pom {
        name.set("Weft $componentName")
        description.set(
            when {
                project.name == "weft-bom" ->
                    "Version platform for the Weft Kotlin Multiplatform libraries."
                isGradlePlugin ->
                    "Gradle plugin that verifies Weft capability wiring, client secrets, and the dependency allowlist."
                else ->
                    "Kotlin Multiplatform library for the Weft $capabilityName capability."
            },
        )
        inceptionYear.set("2026")
        url.set("https://github.com/run-spot/Weft")

        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }

        developers {
            developer {
                id.set("weft-maintainers")
                name.set("Weft Maintainers")
                email.set(providers.gradleProperty("POM_DEVELOPER_EMAIL").get())
                url.set("https://github.com/run-spot/Weft")
                organization.set("Weft")
                organizationUrl.set("https://github.com/run-spot/Weft")
            }
        }

        scm {
            url.set("https://github.com/run-spot/Weft")
            connection.set("scm:git:https://github.com/run-spot/Weft.git")
            developerConnection.set("scm:git:ssh://git@github.com/run-spot/Weft.git")
        }
    }
}
