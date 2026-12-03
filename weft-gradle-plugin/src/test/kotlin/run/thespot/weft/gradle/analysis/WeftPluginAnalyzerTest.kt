package run.thespot.weft.gradle.analysis

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Offline analysis behavior: installed plugin types, required lookups, credential literals, and
 * health check discovery.
 */
class WeftPluginAnalyzerTest {
    @Test
    fun failsWhenComposableHasNoPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/ComposablePreview.kt" to """
                import androidx.compose.runtime.Composable

                @Composable
                fun Screen() {
                    Text("Hello")
                }
            """.trimIndent(),
        )
        assertFalse(analysis.isValid)
        assertTrue(WeftReport.offline(analysis).contains("Screen"))
        assertTrue(WeftReport.offline(analysis).contains("src/commonMain/kotlin/ComposablePreview.kt:4"))
    }

    @Test
    fun failsWhenCanonicalFullyQualifiedComposableAnnotationHasNoPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/FullyQualifiedTarget.kt" to """
                @androidx.compose.runtime.Composable
                fun FullyQualifiedTarget() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun acceptsUniquePreviewWrapperCallingParameterizedTarget() {
        val analysis = analyze(
            "src/commonMain/kotlin/Account.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Composable
                fun AccountCard(accountName: String, isActive: Boolean) {}

                @Preview
                @Composable
                fun AccountCardPreview() {
                    AccountCard("Ada", true)
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun acceptsCanonicalFullyQualifiedComposableAndPreviewAnnotations() {
        val analysis = analyze(
            "src/commonMain/kotlin/FullyQualified.kt" to """
                @androidx.compose.runtime.Composable
                @androidx.compose.ui.tooling.preview.Preview
                fun FullyQualifiedScreen() {}
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun acceptsCrossFileWrapperWithDirectCrossPackageImport() {
        val analysis = analyze(
            "src/commonMain/kotlin/sample/screen/AccountCard.kt" to """
                package sample.screen

                import androidx.compose.runtime.Composable

                @Composable
                fun AccountCard(accountName: String) {}
            """.trimIndent(),
            "src/commonMain/kotlin/sample/preview/AccountCardPreview.kt" to """
                package sample.preview

                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview
                import sample.screen.AccountCard

                @Preview
                @Composable
                fun AccountCardPreview() {
                    AccountCard("Ada")
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun leavesSameNameOverloadsIncludingNonComposableOverloadUncovered() {
        val analysis = analyze(
            "src/commonMain/kotlin/Overloads.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Composable
                fun SharedScreen(title: String) {}

                fun SharedScreen() {}

                @Preview
                @Composable
                fun SharedScreenPreview() {
                    SharedScreen("Home")
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun leavesSameNameComposableTargetsInDifferentOwnersUncovered() {
        val analysis = analyze(
            "src/commonMain/kotlin/Owners.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                class FirstOwner {
                    @Composable
                    fun OwnedScreen() {}

                    @Preview
                    @Composable
                    fun OwnedScreenPreview() {
                        OwnedScreen()
                    }
                }

                class SecondOwner {
                    @Composable
                    fun OwnedScreen() {}
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun leavesConflictingExplicitImportsUncovered() {
        val analysis = analyze(
            "src/commonMain/kotlin/first/SharedScreen.kt" to """
                package first

                import androidx.compose.runtime.Composable

                @Composable
                fun SharedScreen() {}
            """.trimIndent(),
            "src/commonMain/kotlin/second/SharedScreen.kt" to """
                package second

                import androidx.compose.runtime.Composable

                @Composable
                fun SharedScreen() {}
            """.trimIndent(),
            "src/commonMain/kotlin/previews/SharedScreenPreview.kt" to """
                package previews

                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview
                import first.SharedScreen
                import second.SharedScreen

                @Preview
                @Composable
                fun SharedScreenPreview() {
                    SharedScreen()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun leavesQualifiedWrapperCallsUncovered() {
        val analysis = analyze(
            "src/commonMain/kotlin/Qualified.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                object Screens {
                    @Composable
                    fun QualifiedScreen() {}
                }

                @Preview
                @Composable
                fun QualifiedScreenPreview() {
                    Screens.QualifiedScreen()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun leavesFullyQualifiedCrossPackageWrapperCallsUncovered() {
        val analysis = analyze(
            "src/commonMain/kotlin/sample/screen/PackageQualifiedScreen.kt" to """
                package sample.screen

                import androidx.compose.runtime.Composable

                @Composable
                fun PackageQualifiedScreen() {}
            """.trimIndent(),
            "src/commonMain/kotlin/sample/preview/PackageQualifiedScreenPreview.kt" to """
                package sample.preview

                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun PackageQualifiedScreenPreview() {
                    sample.screen.PackageQualifiedScreen()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun previewableNearMatchDoesNotCountAsPreviewCoverage() {
        val analysis = analyze(
            "src/commonMain/kotlin/Previewable.kt" to """
                import androidx.compose.runtime.Composable

                annotation class Previewable

                @Composable
                fun NearMatchTarget() {}

                @Previewable
                @Composable
                fun NearMatchTargetWrapper() {
                    NearMatchTarget()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun leavesWildcardOnlyCrossPackageCallsUncovered() {
        val analysis = analyze(
            "src/commonMain/kotlin/sample/target/WildcardScreen.kt" to """
                package sample.target

                import androidx.compose.runtime.Composable

                @Composable
                fun WildcardScreen() {}
            """.trimIndent(),
            "src/commonMain/kotlin/sample/preview/WildcardScreenPreview.kt" to """
                package sample.preview

                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview
                import sample.target.*

                @Preview
                @Composable
                fun WildcardScreenPreview() {
                    WildcardScreen()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun failsWhenImportAliasedComposableHasNoPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/ImportAlias.kt" to """
                import androidx.compose.runtime.Composable as C

                @C
                fun ImportAliasedScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun acceptsImportAliasedPreviewWrapper() {
        val analysis = analyze(
            "src/commonMain/kotlin/ImportAliasPreview.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview as P

                @Composable
                fun ImportAliasTarget() {}

                @P
                @Composable
                fun ImportAliasTargetPreview() {
                    ImportAliasTarget()
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun failsWhenChainedSourceComposableTypealiasHasNoPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/Typealias.kt" to """
                typealias BaseComposable = androidx.compose.runtime.Composable
                typealias ScreenComposable = BaseComposable

                @ScreenComposable
                fun TypealiasedScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun acceptsChainedSourceComposableAndPreviewTypealiases() {
        // External/library-defined typealiases cannot be resolved by this scanner; only local source
        // typealias chains to the exact Compose annotation identities are covered here.
        val analysis = analyze(
            "src/commonMain/kotlin/TypealiasPreview.kt" to """
                typealias BaseComposable = androidx.compose.runtime.Composable
                typealias ScreenComposable = BaseComposable
                typealias BasePreview = androidx.compose.ui.tooling.preview.Preview
                typealias ScreenPreview = BasePreview

                @ScreenComposable
                fun TypealiasedTarget() {}

                @ScreenPreview
                @ScreenComposable
                fun TypealiasedTargetPreview() {
                    TypealiasedTarget()
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun resolvesImportedSourceComposableTypealiasAcrossPackages() {
        val analysis = analyze(
            "src/commonMain/kotlin/shared/ComposeAliases.kt" to """
                package shared

                typealias SharedComposable = androidx.compose.runtime.Composable
            """.trimIndent(),
            "src/commonMain/kotlin/feature/Screen.kt" to """
                package feature

                import shared.SharedComposable

                @SharedComposable
                fun CrossPackageAliasScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        assertEquals("CrossPackageAliasScreen", analysis.missingPreviews.single().name)
        assertTrue(analysis.unsupportedAnnotationAliases.isEmpty())
    }

    @Test
    fun resolvesImportedSourcePreviewTypealiasAcrossPackages() {
        val analysis = analyze(
            "src/commonMain/kotlin/shared/ComposeAliases.kt" to """
                package shared

                typealias SharedComposable = androidx.compose.runtime.Composable
                typealias SharedPreview = androidx.compose.ui.tooling.preview.Preview
            """.trimIndent(),
            "src/commonMain/kotlin/feature/Screen.kt" to """
                package feature

                import shared.SharedComposable
                import shared.SharedPreview

                @SharedComposable
                fun CrossPackagePreviewTarget() {}

                @SharedPreview
                @SharedComposable
                fun CrossPackagePreview() {
                    CrossPackagePreviewTarget()
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
        assertEquals(1, analysis.previewCount)
        assertEquals(2, analysis.composableCount)
    }

    @Test
    fun failsWithUnsupportedUnresolvedSourceTypealiasFunctionAnnotation() {
        val analysis = analyze(
            "src/commonMain/kotlin/UnresolvedTypealias.kt" to """
                typealias LocalComposeMarker = MissingComposableAlias

                @LocalComposeMarker
                fun UnresolvedAliasScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        val report = WeftReport.offline(analysis)
        assertTrue(report.contains("LocalComposeMarker"), report)
        assertTrue(report.contains("unsupported", ignoreCase = true), report)
        assertTrue(report.contains("androidx.compose.runtime.Composable"), report)
    }

    @Test
    fun ignoresResolvableNonComposeAliasesAndWrongPackageAnnotationNames() {
        val analysis = analyze(
            "src/commonMain/kotlin/foo/Annotations.kt" to """
                package foo

                annotation class Composable
                annotation class Preview
            """.trimIndent(),
            "src/commonMain/kotlin/sample/Aliases.kt" to """
                package sample

                typealias LocalComposable = foo.Composable
                typealias LocalPreview = foo.Preview

                @LocalComposable
                fun BusinessScreen() {}

                @LocalPreview
                fun BusinessPreviewMarker() {}
            """.trimIndent(),
            "src/commonMain/kotlin/sample/WrongPackage.kt" to """
                package sample

                import foo.Composable
                import foo.Preview

                @Composable
                fun WrongPackageScreen() {}

                @Preview
                fun WrongPackagePreviewMarker() {}
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun functionSuppressionOnlyExemptsAnnotatedFunction() {
        val analysis = analyze(
            "src/commonMain/kotlin/Embedded.kt" to """
                import androidx.compose.runtime.Composable

                // WEFT_MISSING_COMPOSE_PREVIEW: embedded in the host app, no standalone preview needed
                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                @Composable
                fun EmbeddedScreen() {}

                @Composable
                fun SiblingScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        val report = WeftReport.offline(analysis)
        assertTrue(report.contains("SiblingScreen"), report)
        assertFalse(report.contains("EmbeddedScreen"), report)
    }

    @Test
    fun whitespaceOnlyReasonMarkerDoesNotSuppressMissingPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/WhitespaceReason.kt" to """
                import androidx.compose.runtime.Composable

                // WEFT_MISSING_COMPOSE_PREVIEW:${"   "}
                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                @Composable
                fun WhitespaceReasonScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun emptyReasonMarkerDoesNotSuppressMissingPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/EmptyReason.kt" to """
                import androidx.compose.runtime.Composable

                // WEFT_MISSING_COMPOSE_PREVIEW:
                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                @Composable
                fun EmptyReasonScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun blankLineBetweenReasonAndSuppressionDoesNotSuppressMissingPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/SeparatedReason.kt" to """
                import androidx.compose.runtime.Composable

                // WEFT_MISSING_COMPOSE_PREVIEW: intended to be a valid reason

                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                @Composable
                fun SeparatedReasonScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun interveningCommentBetweenReasonAndSuppressionDoesNotSuppressMissingPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/CommentedReason.kt" to """
                import androidx.compose.runtime.Composable

                // WEFT_MISSING_COMPOSE_PREVIEW: intended to be a valid reason
                // This comment breaks adjacency.
                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                @Composable
                fun CommentedReasonScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun ignoresNonComposeComposableAndPreviewImportAliases() {
        val analysis = analyze(
            "src/commonMain/kotlin/foo/Annotations.kt" to """
                package foo

                annotation class Composable
                annotation class Preview
            """.trimIndent(),
            "src/commonMain/kotlin/sample/ImportAlias.kt" to """
                package sample

                import androidx.compose.runtime.Composable
                import foo.Composable as C
                import foo.Preview as P

                @C
                fun NonComposeAliasScreen() {}

                @Composable
                fun AliasCoverageTarget() {}

                @P
                @Composable
                fun AliasCoverageWrapper() {
                    AliasCoverageTarget()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        val report = WeftReport.offline(analysis)
        assertTrue(report.contains("AliasCoverageTarget"), report)
        assertFalse(report.contains("NonComposeAliasScreen"), report)
        assertFalse(report.contains("unsupported", ignoreCase = true), report)
        assertFalse(report.contains("unresolved", ignoreCase = true), report)
    }

    @Test
    fun acceptsLegacyPreviewWrapper() {
        val analysis = analyze(
            "src/commonMain/kotlin/LegacyPreview.kt" to """
                import androidx.compose.runtime.Composable
                import org.jetbrains.compose.ui.tooling.preview.Preview

                @Composable
                fun LegacyPreviewTarget() {}

                @Preview
                @Composable
                fun LegacyPreviewTargetWrapper() {
                    LegacyPreviewTarget()
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun reasonlessFunctionSuppressionDoesNotSuppressMissingPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/Reasonless.kt" to """
                import androidx.compose.runtime.Composable

                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                @Composable
                fun ReasonlessScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun fileLevelSuppressionDoesNotSuppressMissingPreview() {
        val analysis = analyze(
            "src/commonMain/kotlin/FileSuppressed.kt" to """
                @file:Suppress("WEFT_MISSING_COMPOSE_PREVIEW")

                import androidx.compose.runtime.Composable

                @Composable
                fun FileSuppressedScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun classLevelPreviewSuppressionDoesNotSuppressMember() {
        val analysis = analyze(
            "src/commonMain/kotlin/ClassSuppressed.kt" to """
                import androidx.compose.runtime.Composable

                // WEFT_MISSING_COMPOSE_PREVIEW: class-level suppression must not exempt members
                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                class SuppressedContainer {
                    @Composable
                    fun NestedScreen() {}
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        assertEquals("NestedScreen", analysis.missingPreviews.single().name)
    }

    @Test
    fun ignoresDeclarationOnlyComposableMembers() {
        val analysis = analyze(
            "src/commonMain/kotlin/Contract.kt" to """
                import androidx.compose.runtime.Composable

                interface ScreenContract {
                    @Composable
                    fun draw()
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun ignoresAbstractComposableFunctions() {
        val analysis = analyze(
            "src/commonMain/kotlin/AbstractScreen.kt" to """
                import androidx.compose.runtime.Composable

                abstract class AbstractScreen {
                    @Composable
                    abstract fun render()
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun ignoresExpectComposableDeclarations() {
        val analysis = analyze(
            "src/commonMain/kotlin/ExpectedScreen.kt" to """
                import androidx.compose.runtime.Composable

                @Composable
                expect fun expectedScreen()
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun ignoresComposableFunctionTypeParametersAndValues() {
        val analysis = analyze(
            "src/commonMain/kotlin/Content.kt" to """
                import androidx.compose.runtime.Composable

                fun acceptsContent(content: @Composable () -> Unit) {}

                val content: @Composable () -> Unit = {}
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun previewWithoutComposableDoesNotPreviewComposableTargets() {
        val analysis = analyze(
            "src/commonMain/kotlin/PreviewOnly.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                fun PreviewOnlyMarker() {}

                @Composable
                fun ActualScreen() {}
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun annotationAndCallLookingTextDoesNotCreatePreviewDeclarationsOrCalls() {
        val analysis = analyze(
            "src/commonMain/kotlin/TextOnly.kt" to """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Composable
                fun TextOnlyTarget() {}

                // @Preview @Composable fun TextOnlyTargetPreview() { TextOnlyTarget() }
                val example = "@Preview @Composable fun FakePreview() { TextOnlyTarget() }"
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
    }

    @Test
    fun failureReportIncludesTargetLocationWrapperExampleSuppressionAndExistingSections() {
        val analysis = analyze(
            "src/commonMain/kotlin/ReportFixture.kt" to """
                import androidx.compose.runtime.Composable

                val weft = Weft {
                    install(NaverMap) {
                        applicationKey = ""
                        serviceRoleKey = "super-secret-admin-key-value"
                    }
                }

                @Composable
                fun ReportTarget() {
                    val plugin = LocalWeft.current.get<MissingPlugin>()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        val report = WeftReport.offline(analysis)
        assertTrue(report.contains("src/commonMain/kotlin/ReportFixture.kt:11"), report)
        assertTrue(report.contains("@Preview"), report)
        assertTrue(report.contains("@Composable"), report)
        assertTrue(report.contains("ReportTarget"), report)
        assertTrue(report.contains("WEFT_MISSING_COMPOSE_PREVIEW"), report)
        assertTrue(report.contains("Weft secret verification failed"), report)
        assertTrue(report.contains("Weft plugin verification failed"), report)
        assertTrue(report.contains("Weft credential verification failed"), report)
        assertTrue(report.contains("No Weft plugin types are installed"), report)
        assertFalse(report.contains("super-secret-admin-key-value"), report)
    }

    @Test
    fun passesWhenInstalledPluginProvidesTheResolvedCapability() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                // WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for Weft plugin installation analysis
                val weft = Weft {
                    install(NaverMap) {
                        applicationKey = "naver-app-key"
                    }
                }

                @Composable
                fun Screen() {
                    val map: MapPlugin = LocalWeft.current.get<MapPlugin>()
                }
            """.trimIndent(),
            "src/commonMain/kotlin/NaverMap.kt" to """
                object NaverMap : WeftPlugin<MapConfig, MapPlugin> {
                    override val type: KClass<MapPlugin> = MapPlugin::class
                }
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, "expected no issues")
        assertTrue(analysis.installedTypes.containsKey("MapPlugin"))
        assertEquals(1, analysis.lookups.size)
    }

    @Test
    fun ignoresOptionalLookups() {
        val analysis = analyze(
            "src/commonMain/kotlin/Analytics.kt" to """
                fun track(): AnalyticsPlugin? = weft.getOrNull<AnalyticsPlugin>()
            """.trimIndent(),
        )

        assertTrue(analysis.isValid)
        assertTrue(analysis.lookups.isEmpty())
    }

    @Test
    fun failsWhenRequiredCapabilityIsNotInstalled() {
        val analysis = analyze(
            "src/commonMain/kotlin/Map.kt" to """
                @Composable
                fun WeftMap() {
                    val plugin = LocalWeft.current.get<MapPlugin>()
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        val missing = analysis.missingLookups.single()
        assertEquals("MapPlugin", missing.type)
        assertEquals(3, missing.location.line)

        val message = WeftReport.offline(analysis)
        assertTrue(message.contains("MapPlugin"), message)
        assertTrue(message.contains("src/commonMain/kotlin/Map.kt:3"), message)
        assertTrue(message.contains("getOrNull<MapPlugin>"), message)
    }

    @Test
    fun resolvesPluginThroughExplicitTypeDeclaration() {
        val analysis = analyze(
            "src/commonMain/kotlin/Login.kt" to """
                object WeftLogin : WeftPlugin<LoginConfig, LoginPlugin> {
                    override val type: KClass<LoginPlugin> = LoginPlugin::class
                }
            """.trimIndent(),
            "src/commonMain/kotlin/Screen.kt" to """
                // WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for Weft plugin installation analysis
                val weft = Weft { install(WeftLogin) }

                fun signIn() = weft.get<LoginPlugin>()
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun resolvesMultiLineSupertypeDeclaration() {
        val analysis = analyze(
            "src/commonMain/kotlin/Push.kt" to """
                object WeftPush :
                    WeftPlugin<PushConfig, PushPlugin> {
                    override val pluginName: String = "push"
                }
            """.trimIndent(),
            "src/commonMain/kotlin/Screen.kt" to """
                // WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for Weft plugin installation analysis
                val weft = Weft { install(WeftPush) }

                fun register() = weft.get<PushPlugin>()
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun reportsEmptyCredentialLiteral() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                val weft = Weft {
                    install(NaverMap) {
                        applicationKey = ""
                    }
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        val issue = analysis.credentialIssues.single()
        assertEquals("applicationKey", issue.property)
        assertEquals(CredentialIssueKind.EMPTY, issue.kind)
        assertEquals(3, issue.location.line)
        val message = WeftReport.offline(analysis)
        assertTrue(message.contains("`applicationKey`"), message)
        assertTrue(message.contains("empty string"), message)
    }

    @Test
    fun reportsPlaceholderCredentialLiteral() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                val weft = Weft {
                    install(SupabaseClient) {
                        anonKey = "YOUR_SUPABASE_ANON_KEY"
                        url = "https://project.supabase.co"
                    }
                }
            """.trimIndent(),
        )

        assertFalse(analysis.isValid)
        val issue = analysis.credentialIssues.single()
        assertEquals("anonKey", issue.property)
        assertEquals(CredentialIssueKind.PLACEHOLDER, issue.kind)
        assertTrue(WeftReport.offline(analysis).contains("YOUR_SUPABASE_ANON_KEY"))
    }

    @Test
    fun ignoresNonCredentialLiteralsAndInterpolatedValues() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                val weft = Weft {
                    install(WeftLogin) {
                        title = ""
                        redirectUri = buildRedirectUri()
                        appKey = resolveKey()
                    }
                }
            """.trimIndent(),
        )

        assertTrue(analysis.credentialIssues.isEmpty())
    }

    @Test
    fun ignoresLookupsOnOtherReceivers() {
        val analysis = analyze(
            "src/commonMain/kotlin/Cache.kt" to """
                fun read(map: Map<String, String>) = map.get<String>("key")
            """.trimIndent(),
        )

        assertTrue(analysis.lookups.isEmpty())
        assertTrue(analysis.isValid)
    }

    @Test
    fun collectsLiteralHealthCheckDeclarations() {
        val analysis = analyze(
            "src/commonMain/kotlin/SupabasePlugin.kt" to """
                object SupabaseClient : WeftPlugin<SupabaseConfig, SupabasePlugin> {
                    override val type: KClass<SupabasePlugin> = SupabasePlugin::class

                    override fun healthCheck(plugin: SupabasePlugin): List<WeftHealthCheck> = listOf(
                        WeftHealthCheck(
                            name = "supabase-auth",
                            url = "https://project.supabase.co/auth/v1/health",
                            headers = mapOf("apikey" to "anon-key"),
                        ),
                    )
                }
            """.trimIndent(),
        )

        val check = analysis.healthChecks.single()
        assertEquals("supabase-auth", check.name)
        assertEquals("https://project.supabase.co/auth/v1/health", check.url)
        assertEquals("anon-key", check.headers["apikey"])
        assertEquals("WeftHealthCheck declaration", check.origin)
    }

    @Test
    fun derivesSupabaseProbeFromInstallBlock() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                val weft = Weft {
                    install(SupabaseClient) {
                        url = "https://project.supabase.co/"
                        anonKey = "anon-key"
                    }
                }
            """.trimIndent(),
        )

        val check = analysis.healthChecks.single()
        assertEquals("supabase-auth", check.name)
        assertEquals("https://project.supabase.co/auth/v1/health", check.url)
        assertEquals("anon-key", check.headers["apikey"])
        assertTrue(check.origin.contains("install(SupabaseClient)"))
    }

    @Test
    fun derivesKakaoProbeFromInstallBlock() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                val weft = Weft {
                    install(KakaoMap) {
                        restApiKey = "kakao-rest-key"
                    }
                }
            """.trimIndent(),
        )

        val check = analysis.healthChecks.single()
        assertEquals("kakao-local-api", check.name)
        assertEquals("KakaoAK kakao-rest-key", check.headers["Authorization"])
        assertTrue(check.url.contains("dapi.kakao.com"))
    }

    @Test
    fun readsLookupInsideWeftAppContentAndNestedExpressions() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                fun App(weft: Weft) {
                    WeftApp(weft) {
                        val push = LocalWeft.current.get<PushPlugin>()
                        val login = this.weft.get<LoginPlugin>()
                    }
                }
            """.trimIndent(),
        )

        assertEquals(setOf("PushPlugin", "LoginPlugin"), analysis.missingLookups.map { it.type }.toSet())
    }

    @Test
    fun classLiteralLookupResolvesFromContributionDefinition() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                @Module
                @ComponentScan
                @Configuration
                class AppModule {
                    @Single
                    fun weft(contributions: List<WeftContribution>): Weft = Weft(contributions)
                }

                @Single(binds = [WeftContribution::class])
                class GpsWeftContribution : WeftContribution

                fun locate(weft: Weft) = weft.get(GpsPlugin::class)
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))

        val missing = analyze(
            "src/commonMain/kotlin/Lookup.kt" to """
                fun locate(weft: Weft) = weft.get(GpsPlugin::class)
            """.trimIndent(),
        )
        assertEquals(1, missing.missingLookups.size)
        assertEquals("src/commonMain/kotlin/Lookup.kt", missing.missingLookups.single().location.path)
        assertEquals(1, missing.missingLookups.single().location.line)
        val report = WeftReport.offline(missing)
        assertTrue(report.contains("src/commonMain/kotlin/Lookup.kt:1"), report)
        assertTrue(report.contains("getOrNull<GpsPlugin>"), report)
    }

    @Test
    fun moduleIncludingCapabilityKoinModuleInstallsItsPluginType() {
        val analysis = analyze(
            "src/commonMain/kotlin/App.kt" to """
                @Module(includes = [GpsKoinModule::class])
                class AppModule

                fun locate(weft: Weft) = weft.get(GpsPlugin::class)
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    @Test
    fun classLiteralOptionalLookupNeverFailsTheBuild() {
        val analysis = analyze(
            "src/commonMain/kotlin/Lookup.kt" to """
                fun locate(weft: Weft) = weft.getOrNull(GpsPlugin::class)
            """.trimIndent(),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
        assertTrue(analysis.lookups.isEmpty())
    }

    @Test
    fun designSystemContributionsAreCountedAsInstallations() {
        val duplicate = analyze(
            "src/commonMain/kotlin/App.kt" to """
                val montage = MontageDesignSystemWeftContribution()
                val material = Material3DesignSystemWeftContribution()
            """.trimIndent(),
        )

        assertFalse(duplicate.isValid)
        assertEquals(1, duplicate.duplicateDesignSystemInstalls.size)
        val report = WeftReport.offline(duplicate)
        assertTrue(report.contains("src/commonMain/kotlin/App.kt:1"), report)
        assertTrue(report.contains("src/commonMain/kotlin/App.kt:2"), report)
        assertTrue(report.contains("MontageDesignSystemWeftContribution"), report)
        assertTrue(report.contains("Material3DesignSystemWeftContribution"), report)

        val single = analyze(
            "src/commonMain/kotlin/App.kt" to """
                val montage = MontageDesignSystemWeftContribution()
            """.trimIndent(),
        )
        assertTrue(single.isValid, WeftReport.offline(single))
    }

    @Test
    fun designSystemInstallAndContributionReferenceAreBothCounted() {
        val analysis = WeftPluginAnalyzer(
            WeftAnalysisOptions(pluginTypes = mapOf("MontageDesignSystem" to "WeftDesignSystem")),
        ).analyze(
            listOf(
                KotlinSourceFile(
                    "src/commonMain/kotlin/App.kt",
                    """
                        // WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for design-system installation analysis
                        val weft = Weft { install(MontageDesignSystem) }
                        val contribution = MontageDesignSystemWeftContribution()
                    """.trimIndent(),
                ),
            ),
        )

        assertEquals(1, analysis.duplicateDesignSystemInstalls.size)
    }

    @Test
    fun classLiteralLookupResolvesFromExistingInstallPath() {
        val analysis = WeftPluginAnalyzer(
            WeftAnalysisOptions(pluginTypes = mapOf("Bluetooth" to "BluetoothPlugin")),
        ).analyze(
            listOf(
                KotlinSourceFile(
                    "src/commonMain/kotlin/App.kt",
                    """
                        // WEFT_ALLOW_MANUAL_WEFT_INSTALL: fixture for install lookup analysis
                        val weft = Weft { install(Bluetooth) }
                        fun locate() = weft.get(BluetoothPlugin::class)
                    """.trimIndent(),
                ),
            ),
        )

        assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

    private fun analyze(vararg files: Pair<String, String>): WeftAnalysis {
        val sources = files.map { (path, text) -> KotlinSourceFile(path, text) }
        return WeftPluginAnalyzer(WeftAnalysisOptions()).analyze(sources)
    }

    @Test
    fun duplicateDesignSystemInstallsAreReportedWithLocations() {
        val sources = listOf(
            KotlinSourceFile(
                "src/commonMain/kotlin/App.kt",
                """
                    val weft = Weft {
                        install(MontageDesignSystem)
                        install(Material3DesignSystem)
                    }
                """.trimIndent(),
            ),
        )
        val analysis = WeftPluginAnalyzer(
            WeftAnalysisOptions(
                pluginTypes = mapOf(
                    "MontageDesignSystem" to "WeftDesignSystem",
                    "Material3DesignSystem" to "WeftDesignSystem",
                ),
            ),
        ).analyze(sources)

        assertFalse(analysis.isValid)
        assertEquals(1, analysis.duplicateDesignSystemInstalls.size)
        val report = WeftReport.offline(analysis)
        assertTrue(report.contains("2 design systems"), report)
        assertTrue(report.contains("install(Material3DesignSystem)"), report)
        assertTrue(report.contains("src/commonMain/kotlin/App.kt:3"), report)
    }

    @Test
    fun oneDesignSystemInstallIsValid() {
        val sources = listOf(
            KotlinSourceFile(
                "src/commonMain/kotlin/App.kt",
                """
                    val weft = Weft {
                        install(MontageDesignSystem)
                    }
                """.trimIndent(),
            ),
        )
        val analysis = WeftPluginAnalyzer(
            WeftAnalysisOptions(
                pluginTypes = mapOf("MontageDesignSystem" to "WeftDesignSystem"),
            ),
        ).analyze(sources)

        assertTrue(analysis.duplicateDesignSystemInstalls.isEmpty())
    }

    @kotlin.test.Test
    fun manualWiringIsInvalidAndReportsFixGuidance() {
        val analysis = analyze(
            "Application.kt" to """
                val graph = module { single { TimeSource() } }
            """.trimIndent(),
        )
        val report = WeftReport.offline(analysis)

        kotlin.test.assertFalse(analysis.isValid)
        kotlin.test.assertTrue(report.contains("Weft dependency-injection verification failed"), report)
        kotlin.test.assertTrue(report.contains("@Module @ComponentScan @Configuration"), report)
        kotlin.test.assertTrue(report.contains("WEFT_ALLOW_MANUAL_KOIN_DSL"), report)
    }

    @kotlin.test.Test
    fun annotatedWiringKeepsAnalysisValid() {
        val analysis = analyze(
            "Application.kt" to """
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

        kotlin.test.assertTrue(analysis.isValid, WeftReport.offline(analysis))
    }

}
