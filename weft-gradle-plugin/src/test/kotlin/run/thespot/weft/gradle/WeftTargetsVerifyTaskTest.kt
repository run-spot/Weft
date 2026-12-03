package run.thespot.weft.gradle

import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** `verifyWeftTargets`: declared platform targets, conventions, entry points, AGENTS.md, and HTTP engines. */
class WeftTargetsVerifyTaskTest {
    private lateinit var projectDir: File

    @BeforeTest
    fun setUp() {
        projectDir = Files.createTempDirectory("weft-targets").toFile()
    }

    @AfterTest
    fun tearDown() {
        projectDir.deleteRecursively()
    }

    private fun project(): Project {
        val project = ProjectBuilder.builder().withName("composeApp").withProjectDir(projectDir).build()
        project.plugins.apply("java")
        project.plugins.apply(WeftGradlePlugin::class.java)
        return project
    }

    private fun Project.targetsVerification(): WeftTargetsVerifyTask =
        tasks.getByName("verifyWeftTargets") as WeftTargetsVerifyTask

    private fun writeFile(relativePath: String, content: String): File =
        File(projectDir, relativePath).apply {
            parentFile.mkdirs()
            writeText(content.trimIndent() + "\n")
        }

    private fun configureTask(
        project: Project,
        targets: Set<String>,
        buildContent: String? = null,
        agentContent: String? = null,
        appTargets: Boolean = false,
        multiplatform: Boolean = false,
        compileTasks: Set<String> = emptySet(),
    ): WeftTargetsVerifyTask {
        val task = project.targetsVerification()
        task.targets.set(targets)
        task.appTargets.set(appTargets)
        task.multiplatform.set(multiplatform)
        task.availableCompileTasks.set(compileTasks)
        if (buildContent != null) {
            task.buildFile.set(writeFile("build.gradle.kts", buildContent))
        }
        if (agentContent != null) {
            task.agentDoc.set(writeFile("AGENTS.md", agentContent))
        }
        val srcDir = File(projectDir, "src").apply { mkdirs() }
        task.sourceRoot.set(srcDir)
        return task
    }

    @Test
    fun noDeclaredTargetsPasses() {
        val project = project()
        project.targetsVerification().verify()
    }

    @Test
    fun unknownTargetIdFailsAndListsAllowedIds() {
        val project = project()
        val task = configureTask(
            project = project,
            targets = setOf("toaster"),
            buildContent = """plugins { id("weft.kmp-library") }""",
            agentContent = "# composeApp\n",
        )

        val error = assertFailsWith<GradleException> { task.verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("toaster"), message)
        assertTrue(message.contains("android"), message)
        assertTrue(message.contains("ios"), message)
        assertTrue(message.contains("desktop"), message)
        assertTrue(message.contains("wasm"), message)
    }

    @Test
    fun desktopTargetWithConventionSourceSetAndCompileTaskPasses() {
        File(projectDir, "src/jvmMain").mkdirs()
        val project = project()
        val task = configureTask(
            project = project,
            targets = setOf("desktop"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-desktop")
                }
            """,
            agentContent = "# composeApp\n\nShips Desktop JVM.\n",
            multiplatform = true,
            compileTasks = setOf("compileKotlinJvm"),
        )

        task.verify()
    }

    @Test
    fun missingJvmMainSourceSetFails() {
        val project = project()
        val task = configureTask(
            project = project,
            targets = setOf("desktop"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-desktop")
                }
            """,
            agentContent = "# composeApp\n\nShips Desktop JVM.\n",
            multiplatform = true,
            compileTasks = setOf("compileKotlinJvm"),
        )

        val error = assertFailsWith<GradleException> { task.verify() }
        assertTrue(error.message.orEmpty().contains("src/jvmMain"), error.message.orEmpty())
    }

    @Test
    fun multiplatformModuleWithoutCompileTaskFails() {
        File(projectDir, "src/jvmMain").mkdirs()
        val project = project()
        val task = configureTask(
            project = project,
            targets = setOf("desktop"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-desktop")
                }
            """,
            agentContent = "# composeApp\n\nShips Desktop JVM.\n",
            multiplatform = true,
            compileTasks = emptySet(),
        )

        val error = assertFailsWith<GradleException> { task.verify() }
        assertTrue(error.message.orEmpty().contains("compileKotlinJvm"), error.message.orEmpty())
    }

    @Test
    fun desktopAppShellRequiresMainClassAndFunMain() {
        File(projectDir, "src/jvmMain/kotlin").mkdirs()
        val project = project()
        val missingBoth = configureTask(
            project = project,
            targets = setOf("desktop"),
            buildContent = """
                plugins {
                    id("weft.jvm-app")
                    id("weft.target-desktop")
                }
            """,
            agentContent = "# desktopApp\n\nDesktop JVM entry point.\n",
            appTargets = true,
        )

        val error = assertFailsWith<GradleException> { missingBoth.verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("mainClass"), message)
        assertTrue(message.contains("fun main("), message)

        writeFile("src/jvmMain/kotlin/Main.kt", "fun main() = Unit")
        val valid = configureTask(
            project = project,
            targets = setOf("desktop"),
            buildContent = """
                plugins {
                    id("weft.jvm-app")
                    id("weft.target-desktop")
                }
                compose.desktop {
                    application {
                        mainClass = "run.thespot.demo.MainKt"
                    }
                }
            """,
            agentContent = "# desktopApp\n\nDesktop JVM entry point.\n",
            appTargets = true,
        )
        valid.verify()
    }

    @Test
    fun wasmAppShellRequiresIndexHtmlAndComposeViewport() {
        File(projectDir, "src/wasmJsMain/kotlin").mkdirs()
        val project = project()
        val missingBoth = configureTask(
            project = project,
            targets = setOf("wasm"),
            buildContent = """
                plugins {
                    id("weft.wasm-app")
                    id("weft.target-wasm")
                }
            """,
            agentContent = "# webApp\n\nWeb Wasm entry point.\n",
            appTargets = true,
        )

        val error = assertFailsWith<GradleException> { missingBoth.verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("index.html"), message)
        assertTrue(message.contains("ComposeViewport"), message)

        writeFile("src/wasmJsMain/resources/index.html", "<html><body><div id=\"compose-root\"></div></body></html>")
        writeFile("src/wasmJsMain/kotlin/Main.kt", "fun main() { ComposeViewport(\"compose-root\") {} }")
        missingBoth.verify()
    }

    @Test
    fun androidAppShellRequiresManifestAndSetContent() {
        File(projectDir, "src/main/kotlin").mkdirs()
        val project = project()
        val missingBoth = configureTask(
            project = project,
            targets = setOf("android"),
            buildContent = """
                plugins {
                    id("weft.android-app")
                    id("weft.target-android")
                }
            """,
            agentContent = "# androidApp\n\nAndroid entry point.\n",
            appTargets = true,
        )

        val error = assertFailsWith<GradleException> { missingBoth.verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("AndroidManifest.xml"), message)
        assertTrue(message.contains("setContent"), message)

        writeFile("src/main/AndroidManifest.xml", "<manifest />")
        writeFile("src/main/kotlin/MainActivity.kt", "class MainActivity { fun run() { setContent {} } }")
        missingBoth.verify()
    }

    @Test
    fun agentsDocMustMentionDeclaredTargets() {
        File(projectDir, "src/jvmMain").mkdirs()
        val project = project()
        val missingMention = configureTask(
            project = project,
            targets = setOf("desktop"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-desktop")
                }
            """,
            agentContent = "# composeApp\n\nShared UI root.\n",
        )

        val error = assertFailsWith<GradleException> { missingMention.verify() }
        assertTrue(error.message.orEmpty().contains("AGENTS.md"), error.message.orEmpty())
        assertTrue(error.message.orEmpty().contains("Desktop JVM"), error.message.orEmpty())

        val withMention = configureTask(
            project = project,
            targets = setOf("desktop"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-desktop")
                }
            """,
            agentContent = "# composeApp\n\nShared UI root for Desktop JVM.\n",
        )
        withMention.verify()
    }

    @Test
    fun platformEngineInCommonMainFailsWhileAndroidMainPasses() {
        File(projectDir, "src/androidMain").mkdirs()
        val project = project()
        val invalid = configureTask(
            project = project,
            targets = setOf("android"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-android")
                }
                kotlin {
                    sourceSets {
                        commonMain.dependencies {
                            implementation("io.ktor:ktor-client-okhttp:3.6.2")
                        }
                    }
                }
            """,
            agentContent = "# network\n\nAndroid HTTP adapter.\n",
        )

        val error = assertFailsWith<GradleException> { invalid.verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("ktor-client-okhttp"), message)
        assertTrue(message.contains("build.gradle.kts:8"), message)
        assertTrue(message.contains("commonMain"), message)

        val valid = configureTask(
            project = project,
            targets = setOf("android"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-android")
                }
                kotlin {
                    sourceSets {
                        commonMain.dependencies {
                            implementation("io.ktor:ktor-client-core:3.6.2")
                        }
                        androidMain.dependencies {
                            implementation("io.ktor:ktor-client-okhttp:3.6.2")
                        }
                    }
                }
            """,
            agentContent = "# network\n\nAndroid HTTP adapter.\n",
        )
        valid.verify()
    }

    @Test
    fun jvmAliasNormalizesToDesktop() {
        File(projectDir, "src/jvmMain").mkdirs()
        val project = project()
        val task = configureTask(
            project = project,
            targets = setOf("jvm"),
            buildContent = """
                plugins {
                    id("weft.kmp-library")
                    id("weft.target-desktop")
                }
            """,
            agentContent = "# composeApp\n\nShips Desktop JVM.\n",
            multiplatform = true,
            compileTasks = setOf("compileKotlinJvm"),
        )

        task.verify()
    }
}
