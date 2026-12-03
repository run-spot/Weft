package run.thespot.weft.gradle

import com.sun.net.httpserver.HttpServer
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import run.thespot.weft.gradle.analysis.KotlinSourceFile
import run.thespot.weft.gradle.analysis.WeftAnalysisOptions
import run.thespot.weft.gradle.analysis.WeftPluginAnalyzer
import run.thespot.weft.gradle.analysis.WeftReport
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Wires the plugin into a real Gradle project model and runs both tasks, including the aggregated
 * health check against a local server.
 */
class WeftGradlePluginTest {
    private lateinit var projectDir: File
    private lateinit var server: HttpServer
    private val requestCount = AtomicInteger()
    private var healthStatus = 200

    @BeforeTest
    fun setUp() {
        projectDir = Files.createTempDirectory("weft-verify").toFile()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requestCount.incrementAndGet()
            exchange.sendResponseHeaders(healthStatus, -1)
            exchange.close()
        }
        server.start()
    }

    @AfterTest
    fun tearDown() {
        server.stop(0)
        projectDir.deleteRecursively()
    }

    private val serverUrl: String
        get() = "http://127.0.0.1:${server.address.port}"

    private fun writeSource(relativePath: String, text: String) {
        File(projectDir, relativePath).apply {
            parentFile.mkdirs()
            writeText(text.trimIndent())
        }
    }

    private fun projectWithPlugin(): Project {
        val project = ProjectBuilder.builder().withName("network").withProjectDir(projectDir).build()
        project.plugins.apply("base")
        project.plugins.apply(WeftGradlePlugin::class.java)
        return project
    }

    private fun Project.pluginsVerification() = tasks.getByName("verifyWeftPlugins") as WeftPluginsVerifyTask

    private fun Project.healthVerification() = tasks.getByName("verifyWeftHealth") as WeftHealthCheckTask

    @Test
    fun registersBothTasksAndAddsOfflineCheckToCheck() {
        val project = projectWithPlugin()

        assertNotNull(project.tasks.findByName("verifyWeftPlugins"))
        assertNotNull(project.tasks.findByName("verifyWeftHealth"))
        assertNotNull(project.tasks.findByName("verifyWeftAgents"))
        assertNotNull(project.tasks.findByName("verifyWeftTargets"))
        val checkDependsOn = project.tasks.getByName("check").dependsOn.map { dependency ->
            if (dependency is org.gradle.api.tasks.TaskProvider<*>) dependency.name else dependency.toString()
        }
        assertTrue(checkDependsOn.contains("verifyWeftPlugins"), checkDependsOn.toString())
        assertTrue(checkDependsOn.contains("verifyWeftAgents"), checkDependsOn.toString())
        assertTrue(checkDependsOn.contains("verifyWeftTargets"), checkDependsOn.toString())
    }

    private fun Project.agentsVerification() = tasks.getByName("verifyWeftAgents") as WeftAgentsVerifyTask

    private fun writeAgentDoc(relativePath: String, text: String) {
        writeSource(relativePath, text)
    }

    @Test
    fun agentsCheckFailsWhenTheModuleHasNoAgentDoc() {
        val error = assertFailsWith<GradleException> {
            projectWithPlugin().agentsVerification().verify()
        }
        val message = error.message.orEmpty()
        assertTrue(message.contains("AGENTS.md"), message)
        assertTrue(message.contains("does not exist"), message)
        assertTrue(message.contains("entry points"), message)
        assertTrue(message.contains("landmark"), message)
    }

    @Test
    fun agentsCheckPassesWithEveryLandmarkSection() {
        writeAgentDoc(
            "AGENTS.md",
            "# `:core:network` Library\n\n" +
                "This module owns the shared Ktor and Ktorfit contracts every feature calls, and nothing about UI.\n\n" +
                "## Role\n\nOwns request contracts and platform HTTP engines.\n\n" +
                "## Entry points\n\nStart in `src/commonMain/kotlin/NetworkClient.kt`.\n\n" +
                "## Dependencies\n\nDepends on `:weft-core`; `:feature:home` depends on this module.\n\n" +
                "## Rules\n\nNever expose a vendor SDK type through a common contract.\n\n" +
                "## Verification\n\nRun `./gradlew :core:network:check`.\n",
        )

        projectWithPlugin().agentsVerification().verify()
    }

    @Test
    fun agentsCheckRejectsAPlaceholderDocument() {
        writeAgentDoc("AGENTS.md", "# `:core:network`\n\n## Role\n\nTODO\n")

        val error = assertFailsWith<GradleException> {
            projectWithPlugin().agentsVerification().verify()
        }
        val message = error.message.orEmpty()
        assertTrue(message.contains("placeholder"), message)
        assertTrue(message.contains("entry points or public API"), message)
        assertTrue(message.contains("verification commands"), message)
    }

    @Test
    fun agentsCheckAcceptsAWorkingParentLinkAsTheHierarchySection() {
        val nested = File(projectDir, "core/network").apply { mkdirs() }
        File(projectDir, "core/AGENTS.md").writeText("# Core namespace\n")
        File(nested, "AGENTS.md").writeText(
            "# `:core:network` Library\n\n" +
                "Owns the shared HTTP contracts. Read the parent map at [../AGENTS.md](../AGENTS.md) first.\n\n" +
                "## Role\n\nShared Ktor and Ktorfit contracts for every feature.\n\n" +
                "## Entry points\n\n`src/commonMain/kotlin/NetworkClient.kt`.\n\n" +
                "## Rules\n\nNo vendor SDK types in common contracts.\n\n" +
                "## Verification\n\n`./gradlew :core:network:check`.\n",
        )

        val project = ProjectBuilder.builder().withName("network").withProjectDir(nested).build()
        project.plugins.apply("base")
        project.plugins.apply(WeftGradlePlugin::class.java)

        project.agentsVerification().verify()
    }

    @Test
    fun agentsCheckRejectsALinkThatDoesNotResolve() {
        writeAgentDoc(
            "AGENTS.md",
            "# `:core:network`\n\nSee [../AGENTS.md](../AGENTS.md) for the build map.\n\n" +
                "## Role\n\nShared Ktor and Ktorfit contracts for every feature module in this build.\n\n" +
                "## Entry points\n\n`src/commonMain/kotlin/NetworkClient.kt`.\n\n" +
                "## Rules\n\nNo vendor SDK types in common contracts.\n\n" +
                "## Verification\n\n`./gradlew :core:network:check`.\n",
        )

        val error = assertFailsWith<GradleException> {
            projectWithPlugin().agentsVerification().verify()
        }
        assertTrue(error.message.orEmpty().contains("do not resolve"), error.message.orEmpty())
    }

    @Test
    fun agentsCheckCanBeDisabledForAGeneratedModule() {
        val project = projectWithPlugin()
        project.extensions.getByType(WeftExtension::class.java).requireModuleAgents.set(false)

        project.agentsVerification().verify()
    }

    @Test
    fun offlineCheckFailsWhenCapabilityIsNeverInstalled() {
        writeSource(
            "src/commonMain/kotlin/Map.kt",
            """
            fun WeftMap(weft: Weft) = weft.get<MapPlugin>()
            """,
        )
        val task = projectWithPlugin().pluginsVerification()

        val error = assertFailsWith<GradleException> { task.verify() }
        val message = error.message.orEmpty()
        assertTrue(message.contains("MapPlugin"), message)
        assertTrue(message.contains("src/commonMain/kotlin/Map.kt:1"), message)
    }

    @Test
    fun offlineCheckPassesWithInstallAndLookup() {
        writeSource(
            "src/commonMain/kotlin/Map.kt",
            """
            // WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for plugin installation analysis
            object NaverMap : WeftPlugin<MapConfig, MapPlugin> {
                override val type: KClass<MapPlugin> = MapPlugin::class
            }

            val weft = Weft {
                install(NaverMap) {
                    applicationKey = "naver-app-key"
                }
            }

            fun WeftMap() = LocalWeft.current.get<MapPlugin>()
            """,
        )
        projectWithPlugin().pluginsVerification().verify()
    }

    @Test
    fun offlineCheckFailsOnManualKoinDsl() {
        writeSource(
            "src/commonMain/kotlin/Graph.kt",
            """
            import org.koin.dsl.module

            val graph = module {
                single { "graph" }
            }
            """,
        )
        val error = assertFailsWith<GradleException> {
            projectWithPlugin().pluginsVerification().verify()
        }
        assertTrue(error.message.orEmpty().contains("Koin DSL"), error.message.orEmpty())
    }

    @Test
    fun offlineCheckFailsOnEmptyCredential() {
        writeSource(
            "src/commonMain/kotlin/Map.kt",
            """
            val weft = Weft {
                install(NaverMap) {
                    applicationKey = ""
                }
            }
            """,
        )
        val error = assertFailsWith<GradleException> {
            projectWithPlugin().pluginsVerification().verify()
        }
        assertTrue(error.message.orEmpty().contains("applicationKey"), error.message.orEmpty())
    }

    @Test
    fun offlineCheckFailsOnServiceRoleJwtWithoutPrintingIt() {
        val token = serviceRoleJwt()
        writeSource(
            "src/commonMain/kotlin/Supabase.kt",
            """
            val weft = Weft {
                install(SupabaseClient) {
                    url = "https://project.supabase.co"
                    anonKey = "$token"
                }
            }
            """,
        )

        val error = assertFailsWith<GradleException> {
            projectWithPlugin().pluginsVerification().verify()
        }
        val message = error.message.orEmpty()
        assertTrue(message.contains("Supabase service_role JWT"), message)
        assertTrue(message.contains("src/commonMain/kotlin/Supabase.kt:4"), message)
        assertTrue(message.contains("Supabase Edge Functions"), message)
        assertTrue(!message.contains(token), "the JWT must not be printed")
    }

    @Test
    fun healthCheckRunsTheProbeDerivedFromAnInstallBlock() {
        healthStatus = 200
        writeSource(
            "src/commonMain/kotlin/Supabase.kt",
            """
            val weft = Weft {
                install(SupabaseClient) {
                    url = "$serverUrl"
                    anonKey = "valid-anon-key"
                }
            }
            """,
        )
        projectWithPlugin().healthVerification().verifyHealth()

        assertTrue(requestCount.get() >= 1, "expected the derived Supabase probe to be called")
    }

    @Test
    fun healthCheckFailsWhenTheEndpointRejectsTheCredential() {
        healthStatus = 401
        writeSource(
            "src/commonMain/kotlin/Supabase.kt",
            """
            val weft = Weft {
                install(SupabaseClient) {
                    url = "$serverUrl"
                    anonKey = "revoked-anon-key"
                }
            }
            """,
        )

        val error = assertFailsWith<GradleException> {
            projectWithPlugin().healthVerification().verifyHealth()
        }
        val message = error.message.orEmpty()
        assertTrue(message.contains("supabase-auth"), message)
        assertTrue(message.contains("401"), message)
    }

    @Test
    fun healthCheckFailsBeforeRequestingWhenTheTokenIsBlank() {
        writeSource(
            "src/commonMain/kotlin/Supabase.kt",
            """
            val weft = Weft {
                install(SupabaseClient) {
                    url = "$serverUrl"
                    anonKey = ""
                }
            }
            """,
        )

        val error = assertFailsWith<GradleException> {
            projectWithPlugin().healthVerification().verifyHealth()
        }
        assertTrue(error.message.orEmpty().contains("empty value"), error.message.orEmpty())
        assertTrue(requestCount.get() == 0, "no request should be sent with a blank credential")
    }

    @Test
    fun healthCheckRunsConfiguredAndDerivedChecksTogether() {
        healthStatus = 200
        writeSource(
            "src/commonMain/kotlin/Supabase.kt",
            """
            val weft = Weft {
                install(SupabaseClient) {
                    url = "$serverUrl"
                    anonKey = "valid-anon-key"
                }
            }
            """,
        )
        val project = projectWithPlugin()
        val extension = project.extensions.getByType(WeftExtension::class.java)
        extension.healthCheck("custom-endpoint") {
            it.url = "$serverUrl/custom"
            it.header("Authorization", "Bearer custom-token")
        }

        project.healthVerification().verifyHealth()

        assertTrue(requestCount.get() >= 2, "expected both the configured and derived checks to run")
    }

    @Test
    fun offlineCheckFailsWhenComposableHasNoPreview() {
        writeSource(
            "src/commonMain/kotlin/Screen.kt",
            """
            import androidx.compose.runtime.Composable

            @Composable
            fun Screen() {
                Text("Hello")
            }
            """,
        )

        val error = assertFailsWith<GradleException> {
            projectWithPlugin().pluginsVerification().verify()
        }
        val message = error.message.orEmpty()
        assertTrue(message.contains("Screen"), message)
        assertTrue(message.contains("src/commonMain/kotlin/Screen.kt:4"), message)
        assertTrue(message.contains("@Preview"), message)
        assertTrue(message.contains("WEFT_MISSING_COMPOSE_PREVIEW"), message)
    }

    @Test
    fun offlineCheckPassesWithDeterministicPreviewAndLogsCoverageCounts() {
        val source = """
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.tooling.preview.Preview

            @Composable
            fun Screen(title: String) {
                Text(title)
            }

            @Preview
            @Composable
            fun ScreenPreview() {
                Screen("Sample")
            }
        """
        writeSource("src/commonMain/kotlin/Screen.kt", source)

        projectWithPlugin().pluginsVerification().verify()

        val analysis = WeftPluginAnalyzer(WeftAnalysisOptions())
            .analyze(listOf(KotlinSourceFile("src/commonMain/kotlin/Screen.kt", source.trimIndent())))
        val output = WeftReport.verificationSummary(1, analysis)
        assertTrue(
            output.contains("2 composable(s), 1 preview(s)"),
            "Expected successful verification summary to include Compose coverage counts: $output",
        )
    }

    @Test
    fun offlineCheckNeverCallsTheConfiguredHealthCheckEndpoint() {
        writeSource(
            "src/commonMain/kotlin/Screen.kt",
            """
            // WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for offline health-check isolation
            import androidx.compose.runtime.Composable
            import androidx.compose.ui.tooling.preview.Preview

            val weft = Weft {
                install(SupabaseClient) {
                    url = "$serverUrl"
                    anonKey = "valid-anon-key"
                }
            }

            @Composable
            fun Screen() {
                Text("Hello")
            }

            @Preview
            @Composable
            fun ScreenPreview() {
                Screen()
            }
            """,
        )
        val project = projectWithPlugin()
        val extension = project.extensions.getByType(WeftExtension::class.java)
        extension.healthCheck("never-called") {
            it.url = "$serverUrl/offline"
        }

        project.pluginsVerification().verify()

        assertTrue(requestCount.get() == 0, "the offline verification must not send a request")
    }

    private fun serviceRoleJwt(): String {
        val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        fun encode(text: String) = encoder.encodeToString(text.toByteArray(Charsets.UTF_8))
        return listOf(
            encode("""{"alg":"HS256","typ":"JWT"}"""),
            encode("""{"iss":"supabase","role":"service_role","iat":1700000000}"""),
            encode("signature"),
        ).joinToString(".")
    }
}
