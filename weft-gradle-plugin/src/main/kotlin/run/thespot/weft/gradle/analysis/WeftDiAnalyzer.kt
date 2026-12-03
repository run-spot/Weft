package run.thespot.weft.gradle.analysis

/** A dependency-injection or Weft-runtime wiring pattern that Weft does not accept. */
internal enum class DiIssueKind {
    /** The Koin DSL builds the graph instead of Koin Annotations. */
    MANUAL_KOIN_DSL,

    /** App code enumerates plugins in `Weft { install(...) }` instead of aggregating contributions. */
    MANUAL_WEFT_INSTALL,
}

/** One wiring shortcut, reported by `file:line` only. */
internal data class DiIssue(
    val kind: DiIssueKind,
    val location: SourceLocation,
)

/**
 * Finds the two wiring shortcuts a Weft app must not take.
 *
 * The graph is built by Koin Annotations (`@Module`, `@ComponentScan`, `@Configuration`, `@Single`,
 * `@Factory`) and the Weft runtime is built from capability `WeftContribution` values, so each
 * capability module owns its registration. The checks read [KotlinSourceFile.clean], so comments and
 * literal bodies never look like calls.
 *
 * A file can opt out of one check by writing a reason on its own comment line:
 * `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>` or `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`.
 * The marker is file-level and a reason is required, so a runtime-only configuration stays
 * visible in review instead of becoming a silent habit.
 */
internal object WeftDiAnalyzer {
    const val ALLOW_MANUAL_KOIN_DSL = "WEFT_ALLOW_MANUAL_KOIN_DSL"
    const val ALLOW_MANUAL_WEFT_INSTALL = "WEFT_ALLOW_MANUAL_WEFT_INSTALL"

    private val koinDslImport = Regex(
        """(?m)^[ \t]*import[ \t]+org\.koin\.dsl\.(?:module|singleOf|factoryOf|scopedOf|bind|binds)\b""",
    )
    private val moduleBuilder = Regex("""(?<![\w.])module[ \t]*\{""")
    private val weftFactory = Regex("""(?<![\w.])Weft[ \t]*\{""")
    private val installCall = Regex("""\binstall[ \t]*\(""")

    fun analyze(files: List<KotlinSourceFile>): List<DiIssue> {
        val issues = mutableListOf<DiIssue>()
        for (file in files) {
            if (!hasReason(file.text, ALLOW_MANUAL_KOIN_DSL)) {
                koinDslSite(file)?.let { offset ->
                    issues += DiIssue(DiIssueKind.MANUAL_KOIN_DSL, file.locationAt(offset))
                }
            }
            if (!hasReason(file.text, ALLOW_MANUAL_WEFT_INSTALL)) {
                weftInstallSite(file)?.let { offset ->
                    issues += DiIssue(DiIssueKind.MANUAL_WEFT_INSTALL, file.locationAt(offset))
                }
            }
        }
        return issues
    }

    private fun hasReason(source: String, marker: String): Boolean =
        Regex("""(?m)(?://|\*)[ \t]*""" + Regex.escape(marker) + """[ \t]*:[ \t]*\S.*""")
            .containsMatchIn(source)

    private fun koinDslSite(file: KotlinSourceFile): Int? =
        koinDslImport.find(file.clean)?.range?.first ?: moduleBuilder.find(file.clean)?.range?.first

    private fun weftInstallSite(file: KotlinSourceFile): Int? {
        for (match in weftFactory.findAll(file.clean)) {
            val open = match.range.last
            val close = blockEnd(file.clean, open) ?: continue
            if (installCall.containsMatchIn(file.clean.substring(open + 1, close))) {
                return match.range.first
            }
        }
        return null
    }

    private fun blockEnd(source: String, open: Int): Int? {
        var depth = 0
        for (index in open until source.length) {
            when (source[index]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return index
                }
            }
        }
        return null
    }
}
