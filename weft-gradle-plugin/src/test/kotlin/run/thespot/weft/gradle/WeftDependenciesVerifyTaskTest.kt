package run.thespot.weft.gradle

import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.TaskProvider
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `verifyWeftDependencies`: approved libraries pass, an unapproved one fails by coordinate. */
class WeftDependenciesVerifyTaskTest {
    private lateinit var projectDir: File

    @BeforeTest
    fun setUp() {
        projectDir = Files.createTempDirectory("weft-dependencies").toFile()
    }

    @AfterTest
    fun tearDown() {
        projectDir.deleteRecursively()
    }

    private fun project(): Project {
        val project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        project.plugins.apply("java")
        project.plugins.apply(WeftGradlePlugin::class.java)
        return project
    }

    private fun Project.dependenciesVerification() =
        tasks.getByName("verifyWeftDependencies") as WeftDependenciesVerifyTask

    private fun Project.extension() = extensions.getByType(WeftExtension::class.java)

    @Test
    fun approvingTheStandardGroupsPasses() {
        val project = project()
        listOf(
            "io.coil-kt.coil3:coil-core:3.3.0",
            "run.thespot.weft:weft-core:0.1.0-SNAPSHOT",
            "run.thespot.weft:weft-map:0.1.0-SNAPSHOT",
            "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT",
            "de.jensklingenberg.ktorfit:ktorfit-lib-light:2.7.5",
            "org.jetbrains.kotlin:kotlin-stdlib:2.4.21",
            "org.jetbrains.compose.runtime:runtime:1.9.0",
            "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0",
            "io.ktor:ktor-client-core:3.0.0",
            "androidx.core:core-ktx:1.13.1",
            "androidx.compose.ui:ui:1.7.0",
            "com.google.firebase:firebase-messaging:24.0.0",
        ).forEach { coordinate -> project.dependencies.add("implementation", coordinate) }

        project.dependenciesVerification().verify()
    }

    @Test
    fun navigationStackPassesWithTheStandardGroups() {
        val project = project()
        listOf(
            "run.thespot.weft:weft-navigation:0.1.0-SNAPSHOT",
            "org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0",
            "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3:2.10.0",
            "org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0",
            "androidx.navigation3:navigation3-runtime:1.2.0",
        ).forEach { coordinate -> project.dependencies.add("implementation", coordinate) }

        project.dependenciesVerification().verify()
    }

    @Test
    fun directMaterial3IsRejectedWithDesignSystemGuidance() {
        val project = project()
        project.dependencies.add("implementation", "androidx.compose.material3:material3:1.3.0")
        val error = assertFailsWith<GradleException> { project.dependenciesVerification().verify() }
        assertTrue(error.message.orEmpty().contains("weft-designsystem"), error.message.orEmpty())
        assertTrue(error.message.orEmpty().contains("androidx.compose.material3:material3"), error.message.orEmpty())
    }

    @Test
    fun directMontageIsRejected() {
        val project = project()
        project.dependencies.add("implementation", "run.thespot.montage:montage-kmp:0.0.12")
        val error = assertFailsWith<GradleException> { project.dependenciesVerification().verify() }
        assertTrue(error.message.orEmpty().contains("run.thespot.montage:montage-kmp"), error.message.orEmpty())
    }

    @Test
    fun directMiuixIsRejected() {
        val project = project()
        project.dependencies.add("implementation", "top.yukonga.miuix.kmp:miuix-ui:0.9.4")
        assertFailsWith<GradleException> { project.dependenciesVerification().verify() }
    }

    @Test
    fun oneDesignSystemAlonePasses() {
        val project = project()
        project.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")
        project.dependenciesVerification().verify()
    }

    @Test
    fun twoDesignSystemsAreRejected() {
        val project = project()
        project.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")
        project.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-material3:0.1.0-SNAPSHOT")
        val error = assertFailsWith<GradleException> { project.dependenciesVerification().verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("2 design systems"), message)
        assertTrue(message.contains("weft-designsystem-material3"), message)
        assertTrue(message.contains("exactly one"), message)
    }

    @Test
    fun explicitExactApprovalOverridesForbiddenUiRule() {
        val project = project()
        project.extension().allowedDependencies.add("androidx.compose.material3:material3")
        project.dependencies.add("implementation", "androidx.compose.material3:material3:1.3.0")
        project.dependenciesVerification().verify()
    }

    @Test
    fun composeUiRequiresADesignSystem() {
        val project = project()
        project.dependencies.add("implementation", "org.jetbrains.compose.ui:ui:1.7.0")
        val error = assertFailsWith<GradleException> { project.dependenciesVerification().verify() }
        assertTrue(error.message.orEmpty().contains("org.jetbrains.compose.ui:ui"), error.message.orEmpty())
        assertTrue(error.message.orEmpty().contains("design system"), error.message.orEmpty())
    }

    @Test
    fun composeUiWithOneDesignSystemPasses() {
        val project = project()
        project.dependencies.add("implementation", "org.jetbrains.compose.ui:ui:1.7.0")
        project.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")
        project.dependenciesVerification().verify()
    }

    @Test
    fun designSystemRequirementCanBeDisabledForLibraries() {
        val project = project()
        project.extension().requireDesignSystemForComposeUi.set(false)
        project.dependencies.add("implementation", "org.jetbrains.compose.ui:ui:1.7.0")
        project.dependenciesVerification().verify()
    }

    @Test
    fun aDesignSystemLeafMayDeclareItsUnderlyingLibrary() {
        val project = project()
        project.extension().designSystemModule.set(true)
        project.dependencies.add("implementation", "androidx.compose.material3:material3:1.9.0")
        project.dependencies.add("implementation", "top.yukonga.miuix.kmp:miuix-ui:0.9.4")
        project.dependenciesVerification().verify()
    }

    @Test
    fun unapprovedDependencyFailsWithTheCoordinateAndTheFix() {
        val project = project()
        project.dependencies.add("implementation", "com.squareup.moshi:moshi:1.15.0")

        val error = assertFailsWith<GradleException> {
            project.dependenciesVerification().verify()
        }
        val message = error.message.orEmpty()
        assertTrue(message.contains("com.squareup.moshi:moshi"), message)
        assertTrue(message.contains("`implementation`"), message)
        assertTrue(message.contains("allowedDependencyGroups"), message)
        assertTrue(message.contains("allowedDependencies"), message)
    }

    @Test
    fun exactModuleApprovalPasses() {
        val project = project()
        project.extension().allowedDependencies.add("com.squareup.moshi:moshi")
        project.dependencies.add("implementation", "com.squareup.moshi:moshi:1.15.0")

        project.dependenciesVerification().verify()
    }

    @Test
    fun groupApprovalPasses() {
        val project = project()
        project.extension().allowedDependencyGroups.add("com.squareup")
        project.dependencies.add("implementation", "com.squareup.moshi:moshi:1.15.0")

        project.dependenciesVerification().verify()
    }

    @Test
    fun wildcardGroupApprovalPasses() {
        val project = project()
        project.configurations.create("commonMainImplementation")
        project.extension().allowedDependencyGroups.add("com.squareup.*")
        project.dependencies.add("commonMainImplementation", "com.squareup.moshi:moshi:1.15.0")

        project.dependenciesVerification().verify()
    }

    @Test
    fun testSourceSetsAndFileDependenciesAreNotChecked() {
        val project = project()
        project.dependencies.add("testImplementation", "junit:junit:4.13.2")
        project.dependencies.add("testImplementation", "org.mockito:mockito-core:5.11.0")
        project.dependencies.add("implementation", project.files("libs/local.jar"))

        project.dependenciesVerification().verify()
    }

    @Test
    fun reportsEveryConfigurationThatDeclaresTheSameModule() {
        val project = project()
        project.configurations.create("commonMainImplementation")
        project.dependencies.add("implementation", "com.squareup.moshi:moshi:1.15.0")
        project.dependencies.add("commonMainImplementation", "com.squareup.moshi:moshi:1.15.0")

        val error = assertFailsWith<GradleException> {
            project.dependenciesVerification().verify()
        }
        assertTrue(error.message.orEmpty().contains("2 declared dependencies"), error.message.orEmpty())
    }

    @Test
    fun checkIncludesTheWhitelistOnlyWhenEnforced() {
        val lenient = project()
        (lenient as ProjectInternal).evaluate()
        assertFalse(lenient.checkDependencies().contains("verifyWeftDependencies"), lenient.checkDependencies().toString())

        val strictDir = Files.createTempDirectory("weft-dependencies-strict").toFile()
        try {
            val strict = ProjectBuilder.builder().withProjectDir(strictDir).build()
            strict.plugins.apply("java")
            strict.plugins.apply(WeftGradlePlugin::class.java)
            strict.extension().enforceDependencyWhitelist.set(true)
            (strict as ProjectInternal).evaluate()

            assertTrue(
                strict.checkDependencies().contains("verifyWeftDependencies"),
                strict.checkDependencies().toString(),
            )
            assertEquals(true, strict.extension().enforceDependencyWhitelist.get())
        } finally {
            strictDir.deleteRecursively()
        }
    }

    @Test
    fun olderComposeResourcesIsRejectedNamingBothVersions() {
        val project = project()
        project.configurations.create("wasmJsMainImplementation")
        project.dependencies.add(
            "wasmJsMainImplementation",
            "org.jetbrains.compose.components:components-resources:1.10.0",
        )
        project.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")

        val error = assertFailsWith<GradleException> { project.dependenciesVerification().verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("org.jetbrains.compose.components:components-resources:1.10.0"), message)
        assertTrue(message.contains("`wasmJsMainImplementation`"), message)
        assertTrue(message.contains("1.12 or newer"), message)
        assertTrue(message.contains("wasmExports"), message)
    }

    @Test
    fun composeResourcesAtTheFloorPasses() {
        val project = project()
        project.configurations.create("wasmJsMainImplementation")
        project.dependencies.add(
            "wasmJsMainImplementation",
            "org.jetbrains.compose.components:components-resources:1.12.1",
        )
        project.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")

        project.dependenciesVerification().verify()
    }

    @Test
    fun composeResourcesWithoutADeclaredVersionIsNotJudged() {
        val project = project()
        project.configurations.create("wasmJsMainImplementation")
        // A platform manages the version, so the build script states none to compare.
        project.dependencies.add("wasmJsMainImplementation", "org.jetbrains.compose.components:components-resources")
        project.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")

        project.dependenciesVerification().verify()
    }

    @Test
    fun composeResourcesRuleCanBeTunedAndTurnedOff() {
        val upToDate = project()
        upToDate.configurations.create("wasmJsMainImplementation")
        upToDate.dependencies.add(
            "wasmJsMainImplementation",
            "org.jetbrains.compose.components:components-resources:1.12.1",
        )
        upToDate.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")
        upToDate.extension().minimumComposeResourcesVersion.set("1.13")
        val error = assertFailsWith<GradleException> { upToDate.dependenciesVerification().verify() }
        assertTrue(error.message.orEmpty().contains("1.13 or newer"), error.message.orEmpty())

        val optOutDir = Files.createTempDirectory("weft-dependencies-no-resources").toFile()
        try {
            val optOut = ProjectBuilder.builder().withProjectDir(optOutDir).build()
            optOut.plugins.apply("java")
            optOut.plugins.apply(WeftGradlePlugin::class.java)
            optOut.configurations.create("wasmJsMainImplementation")
            optOut.dependencies.add(
                "wasmJsMainImplementation",
                "org.jetbrains.compose.components:components-resources:1.10.0",
            )
            optOut.dependencies.add("implementation", "run.thespot.weft:weft-designsystem-montage:0.1.0-SNAPSHOT")
            optOut.extension().minimumComposeResourcesVersion.set("")

            optOut.dependenciesVerification().verify()
        } finally {
            optOutDir.deleteRecursively()
        }
    }

    @Test
    fun theDefaultComposeResourcesFloorMatchesTheLeafDeclaration() {
        assertEquals("1.12", project().extension().minimumComposeResourcesVersion.get())
    }

    private fun Project.checkDependencies(): List<String> =
        tasks.getByName("check").dependsOn.map { dependency ->
            if (dependency is TaskProvider<*>) dependency.name else dependency.toString()
        }
}
