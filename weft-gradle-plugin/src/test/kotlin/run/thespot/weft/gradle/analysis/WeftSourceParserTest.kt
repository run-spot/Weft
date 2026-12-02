package run.thespot.weft.gradle.analysis

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeftSourceParserTest {
    @Test
    fun comparisonExpressionBodyDoesNotAbsorbLaterFunctionCalls() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() = 1 < 2

                fun later() {
                    Target()
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        assertTrue(preview.isConcrete)
        assertFalse(preview.calls.any { it.name == "Target" }, preview.calls.toString())
    }

    @Test
    fun modifierPrefixedDeclarationEndsExpressionBody() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() = true

                inline suspend fun later() {
                    Target()
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        assertFalse(preview.calls.any { it.name == "Target" }, preview.calls.toString())
    }

    @Test
    fun uninvokedNestedLocalFunctionCallsAreNotDirectPreviewCalls() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() {
                    fun helper() {
                        Target()
                    }
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        assertFalse(preview.calls.any { it.name == "Target" }, preview.calls.toString())
    }

    @Test
    fun expressionBodiedLocalHelperDoesNotConsumeSiblingTargetCall() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() {
                    fun helper() = Unit
                    Target()
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        val helper = parsed.functions.single { it.name == "helper" }
        assertTrue(preview.calls.any { it.name == "Target" }, preview.calls.toString())
        assertFalse(helper.calls.any { it.name == "Target" }, helper.calls.toString())
    }

    @Test
    fun expressionBodiedLocalHelperStopsBeforeSiblingIfStatement() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview(enabled: Boolean) {
                    fun helper() = Unit
                    if (enabled) Target()
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        val helper = parsed.functions.single { it.name == "helper" }
        assertTrue(preview.calls.any { it.name == "Target" }, preview.calls.toString())
        assertFalse(helper.calls.any { it.name == "Target" }, helper.calls.toString())
    }

    @Test
    fun expressionBodiedLocalHelperStopsBeforeSiblingReturnStatement() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() {
                    fun helper() = Unit
                    return Target()
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        val helper = parsed.functions.single { it.name == "helper" }
        assertTrue(preview.calls.any { it.name == "Target" }, preview.calls.toString())
        assertFalse(helper.calls.any { it.name == "Target" }, helper.calls.toString())
    }

    @Test
    fun multilineExpressionBodyKeepsCallChainContinuations() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() =
                    buildText()
                        .plus("suffix")
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        assertTrue(preview.isConcrete)
        assertTrue(preview.calls.any { it.name == "buildText" }, preview.calls.toString())
        assertTrue(preview.calls.any { it.name == "plus" }, preview.calls.toString())
    }

    @Test
    fun multilineBooleanContinuationKeepsFollowingIfExpression() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview(enabled: Boolean) = enabled &&
                    if (enabled) Target() else false
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        assertTrue(preview.calls.any { it.name == "Target" }, preview.calls.toString())
    }

    @Test
    fun unqualifiedTrailingLambdaCallIsRecordedAndControlKeywordsAreFiltered() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() {
                    when {
                        true -> Widget { Text("Hi") }
                    }
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        assertTrue(preview.calls.any { it.name == "Widget" && !it.isQualified }, preview.calls.toString())
        assertFalse(preview.calls.any { it.name == "when" }, preview.calls.toString())
    }

    @Test
    fun qualifiedTrailingLambdaCallIsRecordedAsQualified() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                object Screens {
                    fun Widget(content: () -> Unit) {}
                }

                @Preview
                @Composable
                fun Preview() {
                    Screens.Widget { Text("Hi") }
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        assertTrue(preview.calls.any { it.name == "Widget" && it.isQualified }, preview.calls.toString())
    }

    @Test
    fun trailingLambdaSiblingDoesNotExtendLocalHelperExpressionBody() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() {
                    fun helper() = Unit
                    Widget { Target() }
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        val helper = parsed.functions.single { it.name == "helper" }
        assertTrue(preview.calls.any { it.name == "Widget" }, preview.calls.toString())
        assertFalse(helper.calls.any { it.name == "Widget" }, helper.calls.toString())
    }

    @Test
    fun qualifiedTrailingLambdaSiblingDoesNotExtendLocalHelperExpressionBody() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.tooling.preview.Preview

                @Preview
                @Composable
                fun Preview() {
                    fun helper() = Unit
                    Screens.Widget { Text("Hi") }
                }
            """.trimIndent(),
        )

        val preview = parsed.functions.single { it.name == "Preview" }
        val helper = parsed.functions.single { it.name == "helper" }
        assertTrue(preview.calls.any { it.name == "Widget" && it.isQualified }, preview.calls.toString())
        assertFalse(helper.calls.any { it.name == "Widget" }, helper.calls.toString())
    }

    @Test
    fun ownerPathIdentifiesCompanionAndAnonymousObjects() {
        val parsed = parse(
            """
                abstract class Parent

                class Container {
                    companion object {
                        fun companionMarker() {}
                    }

                    fun makeAnonymous() {
                        val child = object : Parent {
                            fun anonymousMarker() {}
                        }
                    }
                }
            """.trimIndent(),
        )

        val companion = parsed.functions.single { it.name == "companionMarker" }
        val anonymous = parsed.functions.single { it.name == "anonymousMarker" }
        assertTrue(companion.ownerPath.any { "companion" in it.lowercase() }, companion.ownerPath.toString())
        assertTrue(anonymous.ownerPath.any { "anonymous" in it.lowercase() }, anonymous.ownerPath.toString())
    }

    @Test
    fun namedCompanionObjectAppearsOnceInOwnerPath() {
        val parsed = parse(
            """
                class Container {
                    companion object NamedOwner {
                        fun namedCompanionMarker() {}
                    }
                }
            """.trimIndent(),
        )

        val function = parsed.functions.single { it.name == "namedCompanionMarker" }
        assertTrue(function.ownerPath.count { it == "NamedOwner" } == 1, function.ownerPath.toString())
    }

    @Test
    fun exactFunctionSuppressionWithAdjacentReasonIsRecorded() {
        val parsed = parse(
            """
                import androidx.compose.runtime.Composable

                // WEFT_MISSING_COMPOSE_PREVIEW: delegated rendering in the host
                @Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
                @Composable
                fun Embedded() {}
            """.trimIndent(),
        )

        val embedded = parsed.functions.single { it.name == "Embedded" }
        assertTrue(embedded.isSuppressed)
    }

    private fun parse(source: String): ParsedFile =
        WeftSourceParser(KotlinSourceFile(path = "src/commonMain/kotlin/ParserFixture.kt", text = source)).parse()
}
