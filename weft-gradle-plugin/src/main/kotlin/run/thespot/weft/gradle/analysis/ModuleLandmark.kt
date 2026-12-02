package run.thespot.weft.gradle.analysis

/**
 * Decides whether a module's `AGENTS.md` works as a hierarchical landmark.
 *
 * A module document is the map an agent reads before touching the module: it names the module,
 * states what the module owns, where to enter it, what it depends on and what depends on it, the
 * rules that hold inside it, and how to verify it. Keeping that map beside the code lets an agent
 * load one small file per module instead of the whole repository, which is what keeps its context
 * and tokens on the work.
 *
 * The check is structural and forgiving about wording: any heading in the document satisfies a
 * landmark group when it contains one of that group's keywords, and a relative link to a parent
 * `AGENTS.md` satisfies the hierarchy group on its own. It rejects an empty placeholder, because a
 * file that only repeats the module name gives an agent no map at all.
 */
internal object ModuleLandmark {
    /** The landmark file every Weft-managed module keeps at its root. */
    const val FILE_NAME: String = "AGENTS.md"

    /** Narrative text a landmark needs outside headings and fenced code. */
    const val MIN_NARRATIVE_CHARACTERS: Int = 200

    /** One required kind of information, matched by keyword in a heading. */
    internal class Group(
        val label: String,
        val keywords: List<String>,
    )

    internal val groups: List<Group> = listOf(
        Group(
            "role or responsibility",
            listOf("role", "purpose", "responsib", "owns", "overview", "what this"),
        ),
        Group(
            "entry points or public API",
            listOf("entry", "api", "surface", "layout", "structure", "source", "map"),
        ),
        Group(
            "dependencies or hierarchy",
            listOf(
                "depend", "consum", "upstream", "provide", "relation", "parent",
                "child", "leaf", "leaves", "submodule", "neighbor", "hierarch",
            ),
        ),
        Group(
            "module rules",
            listOf("rule", "constraint", "invariant", "policy", "must", "guard", "limit"),
        ),
        Group(
            "verification commands",
            listOf("verif", "check", "test", "validation", "command"),
        ),
    )

    private val titlePattern = Regex("^#\\s+(.+)$")
    private val headingPattern = Regex("^#{2,6}\\s+(.+)$")
    private val agentDocLinkPattern = Regex("(\\.{1,2}/[A-Za-z0-9_./-]*AGENTS\\.md)")
    private val fencePattern = Regex("^\\s*(```|~~~)")
    private val placeholderLines = setOf("todo", "tbd", "wip", "placeholder", "coming soon", "-")

    /**
     * Returns the reasons [document] cannot serve as this module's landmark, or an empty list when
     * it passes. [moduleNames] are the spellings the title may use for the module, and
     * [parentDocExists] says whether a relative `AGENTS.md` link in the document resolves.
     */
    fun evaluate(
        document: String,
        moduleNames: List<String>,
        parentDocExists: Boolean,
    ): List<String> {
        val problems = mutableListOf<String>()
        val parsed = parse(document)

        when {
            parsed.title == null ->
                problems += "the first line is not a `# <module> ...` title, so the document does not announce which module it maps."

            !namesModule(parsed.title, moduleNames) ->
                problems +=
                    "the title \"${parsed.title}\" does not name this module; use one of " +
                        moduleNames.joinToString(", ") { "`$it`" } +
                        " so an agent knows which module it opened."
        }

        if (parsed.narrative.length < MIN_NARRATIVE_CHARACTERS) {
            problems +=
                "it describes the module in ${parsed.narrative.length} character(s) outside headings and code; " +
                    "a landmark needs at least $MIN_NARRATIVE_CHARACTERS, otherwise it is a placeholder rather than a map."
        }

        if (!parentDocExists && !parsed.agentDocLinks.isEmpty()) {
            // A link that does not resolve is worse than no link: it sends the agent to a dead end.
            problems +=
                "the relative AGENTS.md link(s) ${parsed.agentDocLinks.joinToString(", ")} do not resolve to a file."
        }

        val headingText = parsed.headings.joinToString("\n").lowercase()
        val missing = groups.filter { group ->
            group.keywords.none { keyword -> headingText.contains(keyword) } &&
                !(group.label == "dependencies or hierarchy" && parentDocExists)
        }
        if (missing.isNotEmpty()) {
            problems +=
                "no heading covers ${missing.joinToString("; ") { it.label }}. " +
                    "Add one section per landmark so the document answers what an agent needs before reading code."
        }

        return problems
    }

    /** Relative links this document makes to another `AGENTS.md`. */
    fun agentDocLinks(document: String): List<String> =
        agentDocLinkPattern.findAll(document).map { it.groupValues[1] }.distinct().toList()

    private fun namesModule(title: String, moduleNames: List<String>): Boolean {
        val normalizedTitle = normalize(title)
        return moduleNames
            .map { normalize(it) }
            .filter { it.length >= 2 }
            .any { normalizedTitle.contains(it) }
    }

    private fun normalize(value: String): String =
        value.lowercase().filter { character -> character.isLetterOrDigit() }

    private class Parsed(
        val title: String?,
        val headings: List<String>,
        val narrative: String,
        val agentDocLinks: List<String>,
    )

    private fun parse(document: String): Parsed {
        var inFence = false
        var title: String? = null
        val headings = mutableListOf<String>()
        val narrative = mutableListOf<String>()

        for (line in document.lines()) {
            if (fencePattern.containsMatchIn(line)) {
                inFence = !inFence
                continue
            }
            if (inFence) continue
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (title == null && !trimmed.startsWith("##")) {
                val match = titlePattern.matchEntire(trimmed)
                if (match != null) {
                    title = match.groupValues[1].trim()
                    continue
                }
            }
            val heading = headingPattern.matchEntire(trimmed)
            if (heading != null) {
                headings += heading.groupValues[1].trim()
                continue
            }
            if (trimmed.startsWith("#")) continue
            if (trimmed.lowercase() in placeholderLines) continue
            narrative += trimmed
        }

        return Parsed(
            title = title,
            headings = headings,
            narrative = narrative.joinToString(" "),
            agentDocLinks = agentDocLinks(document),
        )
    }
}
