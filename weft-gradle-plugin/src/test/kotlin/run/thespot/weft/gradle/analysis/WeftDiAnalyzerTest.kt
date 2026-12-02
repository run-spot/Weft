package run.thespot.weft.gradle.analysis

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeftDiAnalyzerTest {
    private fun analyze(vararg pairs: Pair<String, String>): WeftAnalysis =
        WeftPluginAnalyzer(WeftAnalysisOptions()).analyze(
            pairs.map { (path, source) -> KotlinSourceFile(path, source) },
        )

    @Test
    fun annotatedGraphAndContributionsPass() {
        val analysis = analyze(
            "App.kt" to """
                @Module
                @ComponentScan
                @Configuration
                class AppWeftModule {
                    @Single
                    fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)
                }

                @KoinApplication
                class AppKoinApplication

                startKoin<AppKoinApplication> { }
            """.trimIndent(),
        )

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun koinDslModuleFails() {
        val analysis = analyze(
            "app/Graph.kt" to """
                package app
                import org.koin.dsl.module

                val graph = module { single { TimeSource() } }
            """.trimIndent(),
        )
        val report = WeftReport.offline(analysis)

        assertEquals(1, analysis.diIssues.size)
        assertEquals(DiIssueKind.MANUAL_KOIN_DSL, analysis.diIssues.single().kind)
        assertTrue(report.contains("app/Graph.kt:2"), report)
        assertTrue(report.contains("Koin Compiler Plugin"), report)
    }

    @Test
    fun koinDslWithoutImportFails() {
        val analysis = analyze("Graph.kt" to "val graph = module { factory { Thing() } }")

        assertEquals(DiIssueKind.MANUAL_KOIN_DSL, analysis.diIssues.single().kind)
    }

    @Test
    fun koinDslAllowMarkerSilencesTheFinding() {
        val source = """
            // WEFT_ALLOW_MANUAL_KOIN_DSL: legacy module kept until the graph moves to annotations
            val graph = module { single { TimeSource() } }
        """.trimIndent()
        assertTrue(analyze("Graph.kt" to source).diIssues.isEmpty())

        val markerWithoutReason = """
            // WEFT_ALLOW_MANUAL_KOIN_DSL:
            val graph = module { single { TimeSource() } }
        """.trimIndent()
        assertEquals(1, analyze("Graph.kt" to markerWithoutReason).diIssues.size)
    }

    @Test
    fun manualWeftInstallFails() {
        val analysis = analyze("App.kt" to "val weft = Weft { install(Gps) }")
        val report = WeftReport.offline(analysis)

        assertEquals(DiIssueKind.MANUAL_WEFT_INSTALL, analysis.diIssues.single().kind)
        assertTrue(report.contains("WeftContribution"), report)
    }

    @Test
    fun manualWeftInstallAllowMarkerSilencesTheFinding() {
        val source = """
            // WEFT_ALLOW_MANUAL_WEFT_INSTALL: native app key is chosen from the active session
            val weft = Weft { install(Gps) }
        """.trimIndent()

        assertTrue(analyze("App.kt" to source).diIssues.isEmpty())
    }

    @Test
    fun contributionAggregationPasses() {
        val analysis = analyze(
            "Runtime.kt" to "val weft = Weft(getAll<WeftContribution>())",
            "Module.kt" to "@Single fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)",
        )

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun installOutsideAWeftFactoryPasses() {
        val analysis = analyze("App.kt" to "fun attach(weft: Weft) { weft.install(Gps) }")

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun commentedInstallDoesNotCount() {
        val analysis = analyze("App.kt" to "// Weft { install(Gps) }")

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun previewOrComposeBracesDoNotConfuseBlockScanning() {
        val analysis = analyze(
            "App.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                val weft = Weft(getAll<WeftContribution>())

                @Preview
                @Composable
                fun Screen() {
                    if (true) {
                        Text("install(Gps)")
                    }
                }
            """.trimIndent(),
        )

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
        assertTrue(analysis.isValid)
    }
}
