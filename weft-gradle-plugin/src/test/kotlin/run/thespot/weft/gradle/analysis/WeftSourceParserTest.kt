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

    private fun parse(source: String): ParsedFile =
        WeftSourceParser(KotlinSourceFile(path = "src/commonMain/kotlin/ParserFixture.kt", text = source)).parse()
}
