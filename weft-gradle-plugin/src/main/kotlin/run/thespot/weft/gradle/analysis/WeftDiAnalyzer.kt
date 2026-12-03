package run.thespot.weft.gradle.analysis

/** A dependency-injection or Weft-runtime wiring pattern that Weft does not accept. */
internal enum class DiIssueKind {
    /** The Koin DSL builds the graph instead of Koin Annotations. */
    MANUAL_KOIN_DSL,

    /** App code enumerates plugins in `Weft { install(...) }` instead of aggregating contributions. */
    MANUAL_WEFT_INSTALL,
    SHARED_BINDING_OVERWRITE,
    DETACHED_CONTRIBUTION,
}

/** One wiring shortcut, reported by `file:line` only. */
internal data class DiIssue(
    val kind: DiIssueKind,
    val location: SourceLocation,
    val type: String? = null,
    val others: List<SourceLocation> = emptyList(),
    val name: String? = null,
)

/**
 * Finds the wiring shortcuts a Weft app must not take.
 *
 * The graph is built by Koin Annotations (`@Module`, `@ComponentScan`, `@Configuration`, `@Single`,
 * `@Factory`) and the Weft runtime is built from capability `WeftContribution` values, so each
 * capability module owns its registration. The checks read [KotlinSourceFile.clean], so comments and
 * literal bodies never look like calls.
 *
 * Two of the checks guard the Koin registry itself. Definitions that share one unqualified binding
 * overwrite each other, because Koin keys instances by type and qualifier, and a contribution bound
 * only under its own type never reaches `getAll<WeftContribution>()`.
 *
 * A file can opt out of one check by writing a reason on its own comment line:
 * `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>`, `// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`,
 * `// WEFT_ALLOW_SHARED_BINDING: <reason>`, or `// WEFT_ALLOW_DETACHED_CONTRIBUTION: <reason>`.
 * Each marker is file-level and a reason is required, so a runtime-only configuration stays
 * visible in review instead of becoming a silent habit.
 */
internal object WeftDiAnalyzer {
    const val ALLOW_MANUAL_KOIN_DSL = "WEFT_ALLOW_MANUAL_KOIN_DSL"
    const val ALLOW_MANUAL_WEFT_INSTALL = "WEFT_ALLOW_MANUAL_WEFT_INSTALL"
    const val ALLOW_SHARED_BINDING = "WEFT_ALLOW_SHARED_BINDING"
    const val ALLOW_DETACHED_CONTRIBUTION = "WEFT_ALLOW_DETACHED_CONTRIBUTION"

    private val sharedBindingTypes = setOf("WeftContribution", "WeftNavEntry")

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
        val parsed = files.map { WeftSourceParser(it).parse() }
        val definitions = parsed.flatMap { it.koinDefinitions }
        // Only the primary binding collides: two definitions whose declared type is the same shared
        // interface overwrite each other in Koin's registry. A definition with its own concrete type
        // and `binds = [WeftContribution::class]` keeps a distinct primary key and is safe.
        val sharedGroups = definitions
            .mapNotNull { definition ->
                definition.bindType
                    ?.takeIf { type -> type in sharedBindingTypes && definition.qualifier == null }
                    ?.let { type -> type to definition }
            }
            .groupBy({ it.first }, { it.second })
        sharedGroups.forEach { (type, group) ->
            if (group.size < 2) return@forEach
            val ordered = group.sortedWith(compareBy({ it.location.path }, { it.location.line }, { it.location.column }))
            ordered.forEach { definition ->
                val file = files.firstOrNull { it.path == definition.location.path }
                if (file != null && !hasReason(file.text, ALLOW_SHARED_BINDING)) {
                    issues += DiIssue(
                        DiIssueKind.SHARED_BINDING_OVERWRITE,
                        definition.location,
                        type = type,
                        others = ordered.filter { it !== definition }.map { it.location },
                        name = definition.name,
                    )
                }
            }
        }

        val aggregatedTypes = linkedSetOf<String>()
        parsed.forEachIndexed { index, source ->
            Regex("""\.\s*getAll\s*<\s*([A-Za-z_][A-Za-z0-9_.]*)\s*>""").findAll(
                files[index].clean,
            ).forEach { match ->
                SourceText.simpleName(match.groupValues[1])?.takeIf { it in sharedBindingTypes }?.let(aggregatedTypes::add)
            }
            source.koinDefinitions.flatMap { it.parameters }.forEach { parameter ->
                if (parameter.name in setOf("List", "Iterable")) {
                    parameter.arguments.filterTo(aggregatedTypes) { it in sharedBindingTypes }
                }
            }
        }
        if (aggregatedTypes.isNotEmpty()) {
            definitions.forEach { definition ->
                if (definition.bindType?.let { it in sharedBindingTypes } == true) return@forEach
                for (type in aggregatedTypes) {
                    val provides = definition.bindType == type || type in definition.binds || type in definition.supertypes ||
                        (type == "WeftContribution" && definition.bindType?.endsWith("WeftContribution") == true)
                    if (!provides || definition.bindType == type || type in definition.binds || definition.qualifier != null) continue
                    val file = files.firstOrNull { it.path == definition.location.path }
                    if (file != null && !hasReason(file.text, ALLOW_DETACHED_CONTRIBUTION)) {
                        issues += DiIssue(
                            DiIssueKind.DETACHED_CONTRIBUTION,
                            definition.location,
                            type = type,
                            name = definition.name,
                        )
                    }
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
