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

    @Test
    fun repeatedWeftContributionBindingsAreReported() {
        val analysis = analyze("GrrAppModule.kt" to """
            @Single fun gps(): WeftContribution = GpsContribution()
            @Single fun login(): WeftContribution = LoginContribution()
            @Single fun push(): WeftContribution = PushContribution()
            @Single fun map(): WeftContribution = MapContribution()
            @Single fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)
        """.trimIndent())
        val report = WeftReport.offline(analysis)

        assertEquals(4, analysis.diIssues.count { it.kind == DiIssueKind.SHARED_BINDING_OVERWRITE })
        assertTrue(report.contains("WeftContribution"), report)
        assertTrue(report.contains("GrrAppModule.kt:1") && report.contains("GrrAppModule.kt:2"), report)
        assertTrue(report.contains("binds = [WeftContribution::class]"), report)
        assertTrue(report.contains("MissingWeftPluginException"), report)
    }

    @Test
    fun concreteContributionBindingsWithBindsPass() {
        val analysis = analyze("Module.kt" to """
            @Single(binds = [WeftContribution::class]) fun gps(): GpsWeftContribution = GpsWeftContribution()
            @Single(binds = [WeftContribution::class]) fun login(): LoginWeftContribution = LoginWeftContribution()
            @Single(binds = [WeftContribution::class]) fun push(): PushWeftContribution = PushWeftContribution()
            @Single(binds = [WeftContribution::class]) fun map(): MapWeftContribution = MapWeftContribution()
            @Single fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)
        """.trimIndent())

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun namedSharedBindingDoesNotCollideWithUnqualifiedBinding() {
        val analysis = analyze("Module.kt" to """
            @Single fun defaultContribution(): WeftContribution = DefaultContribution()
            @Single @Named("gps") fun gpsContribution(): WeftContribution = GpsContribution()
        """.trimIndent())

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun annotatedClassesWithDistinctTypesDoNotOverwriteEachOther() {
        val analysis = analyze("Module.kt" to """
            @Single class GpsContribution : WeftContribution
            @Single class LoginContribution : WeftContribution
        """.trimIndent())

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun annotatedContributionClassesWithoutBindsAreDetached() {
        val analysis = analyze("Module.kt" to """
            @Single fun weft(c: List<WeftContribution>): Weft = Weft(c)
            @Single class GpsContribution : WeftContribution
        """.trimIndent())

        assertEquals(1, analysis.diIssues.count { it.kind == DiIssueKind.DETACHED_CONTRIBUTION })
    }

    @Test
    fun navigationEntriesWithBindsAndGetAllPass() {
        val analysis = analyze("Navigation.kt" to """
            val entries = koin.getAll<WeftNavEntry>()
            @Factory(binds = [WeftNavEntry::class]) class HomeNavEntry : WeftNavEntry
            @Factory(binds = [WeftNavEntry::class]) class MapNavEntry : WeftNavEntry
            @Factory(binds = [WeftNavEntry::class]) class LoginNavEntry : WeftNavEntry
        """.trimIndent())

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun concreteContributionWithoutSharedBindingIsDetached() {
        val analysis = analyze("Module.kt" to """
            @Single fun weft(c: List<WeftContribution>): Weft = Weft(c)
            @Single fun gps(): GpsWeftContribution = GpsWeftContribution()
        """.trimIndent())

        assertEquals(1, analysis.diIssues.count { it.kind == DiIssueKind.DETACHED_CONTRIBUTION })
    }

    @Test
    fun concreteContributionWithSharedBindingIsReachable() {
        val analysis = analyze("Module.kt" to """
            @Single fun weft(c: List<WeftContribution>): Weft = Weft(c)
            @Single(binds = [WeftContribution::class]) fun gps(): GpsWeftContribution = GpsWeftContribution()
        """.trimIndent())

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }

    @Test
    fun navigationEntriesAreCheckedAgainstGetAllAggregation() {
        val withBinds = analyze("Navigation.kt" to """
            val entries = koin.getAll<WeftNavEntry>()
            @Factory(binds = [WeftNavEntry::class]) class A : WeftNavEntry
        """.trimIndent())
        assertTrue(withBinds.diIssues.isEmpty(), withBinds.diIssues.toString())

        val withoutBinds = analyze("Navigation.kt" to """
            val entries = koin.getAll<WeftNavEntry>()
            @Factory class A : WeftNavEntry
        """.trimIndent())
        assertEquals(1, withoutBinds.diIssues.count { it.kind == DiIssueKind.DETACHED_CONTRIBUTION })
    }

    @Test
    fun sharedBindingMarkerRequiresAReason() {
        val allowed = analyze("Module.kt" to """
            // WEFT_ALLOW_SHARED_BINDING: preserved while the provider modules are migrated
            @Single fun first(): WeftContribution = First()
            @Single fun second(): WeftContribution = Second()
        """.trimIndent())
        assertTrue(allowed.diIssues.none { it.kind == DiIssueKind.SHARED_BINDING_OVERWRITE })

        val noReason = analyze("Module.kt" to """
            // WEFT_ALLOW_SHARED_BINDING:
            @Single fun first(): WeftContribution = First()
            @Single fun second(): WeftContribution = Second()
        """.trimIndent())
        assertEquals(2, noReason.diIssues.count { it.kind == DiIssueKind.SHARED_BINDING_OVERWRITE })
    }

    @Test
    fun definitionsInCommentsAndStringLiteralsAreIgnored() {
        val analysis = analyze("Module.kt" to """
            // @Single fun fake(): WeftContribution = Fake()
            val example = "@Single fun fake(): WeftContribution = Fake()"
        """.trimIndent())

        assertTrue(analysis.diIssues.isEmpty(), analysis.diIssues.toString())
    }
}
