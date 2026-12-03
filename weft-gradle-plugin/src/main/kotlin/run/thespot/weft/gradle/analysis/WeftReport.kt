package run.thespot.weft.gradle.analysis

/** Renders analysis results as the message a failing task shows. */
internal object WeftReport {
    fun offline(analysis: WeftAnalysis): String {
        val sections = mutableListOf<String>()

        if (analysis.secretIssues.isNotEmpty()) {
            sections += secretSection(analysis)
        }

        if (analysis.missingLookups.isNotEmpty()) {
            val byType = analysis.missingLookups.groupBy { it.type }
            sections += buildString {
                appendLine(
                    "Weft plugin verification failed: ${byType.size} required plugin " +
                        "type${if (byType.size == 1) " is" else "s are"} not installed.",
                )
                byType.forEach { (type, lookups) ->
                    val places = lookups.joinToString(", ") { it.location.toString() }
                    appendLine()
                    appendLine("- `$type` is resolved at $places, but no installed plugin provides it.")
                }
                appendLine()
                appendLine(
                    "Install a plugin whose `type` is that capability, for example " +
                        "`Weft { install(NaverMap) }`, or read it optionally with `getOrNull<${
                            byType.keys.first()
                        }>()` when the capability is optional.",
                )
                appendLine("Both `get<T>()` and `get(X::class)` lookups are checked.")
            }
        }

        if (analysis.credentialIssues.isNotEmpty()) {
            sections += buildString {
                appendLine(
                    "Weft credential verification failed: ${analysis.credentialIssues.size} " +
                        "configured value${if (analysis.credentialIssues.size == 1) " is" else "s are"} " +
                        "empty or a placeholder.",
                )
                analysis.credentialIssues.forEach { issue ->
                    appendLine()
                    append(
                        "- `install(${issue.plugin})` at ${issue.location} sets " +
                            "`${issue.property}` to ",
                    )
                    append(
                        when (issue.kind) {
                            CredentialIssueKind.EMPTY -> "an empty string"
                            // Usually a harmless placeholder, but a value shaped like a real token is
                            // masked before it can reach the log.
                            CredentialIssueKind.PLACEHOLDER -> "\"${SecretRules.mask(issue.value)}\""
                        },
                    )
                    appendLine(".")
                }
                appendLine()
                append(
                    "Provide the real value, or read it from the environment or a secret store, " +
                        "before shipping this configuration.",
                )
            }
        }

        if (analysis.missingPreviews.isNotEmpty()) {
            sections += previewSection(analysis)
        }

        if (analysis.unsupportedAnnotationAliases.isNotEmpty()) {
            sections += unsupportedAliasSection(analysis)
        }

        val existingDiIssues = analysis.diIssues.filter {
            it.kind == DiIssueKind.MANUAL_KOIN_DSL || it.kind == DiIssueKind.MANUAL_WEFT_INSTALL
        }
        if (existingDiIssues.isNotEmpty()) sections += diSection(existingDiIssues)
        val sharedBindingIssues = analysis.diIssues.filter { it.kind == DiIssueKind.SHARED_BINDING_OVERWRITE }
        if (sharedBindingIssues.isNotEmpty()) sections += sharedBindingSection(sharedBindingIssues)
        val detachedIssues = analysis.diIssues.filter { it.kind == DiIssueKind.DETACHED_CONTRIBUTION }
        if (detachedIssues.isNotEmpty()) sections += detachedContributionSection(detachedIssues)

        if (analysis.duplicateDesignSystemInstalls.isNotEmpty()) sections += designSystemSection(analysis)

        sections += installedSummary(analysis)
        return sections.joinToString("\n\n")
    }

    /**
     * Reports every concrete composable that no scanned preview covers.
     *
     * The message names the target and its location only; it never reproduces source. The wrapper
     * example and the suppression contract are written out because the failure has to be fixable
     * without opening this documentation.
     */
    private fun previewSection(analysis: WeftAnalysis): String = buildString {
        val missing = analysis.missingPreviews
        appendLine(
            "Weft Compose preview verification failed: ${missing.size} composable(s) have no preview.",
        )
        missing.forEach { finding ->
            appendLine()
            appendLine("- `${finding.name}` at ${finding.location} has no @Preview coverage.")
            appendLine(
                "  Add @Preview @Composable fun ${finding.name}Preview() { ${finding.name}(...) } " +
                    "with deterministic sample data, or, when the function cannot render in a preview,",
            )
            appendLine("  put `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` on the line directly above")
            appendLine(
                "  @Suppress(\"WEFT_MISSING_COMPOSE_PREVIEW\") on this function only. A blank line or " +
                    "another comment before the suppression invalidates it.",
            )
        }
    }

    /**
     * Reports source typealias annotations the structural scanner cannot resolve.
     *
     * External typealiases are outside the scanner's guarantee; a source-declared one that does not
     * resolve to a Compose identity in the scanned tree is a finding rather than a silent skip.
     */
    private fun unsupportedAliasSection(analysis: WeftAnalysis): String = buildString {
        val aliases = analysis.unsupportedAnnotationAliases
        appendLine(
            "Weft Compose preview verification failed: ${aliases.size} source typealias " +
                "annotation${if (aliases.size == 1) " is" else "s are"} unsupported.",
        )
        aliases.forEach { finding ->
            appendLine()
            appendLine(
                "- `${finding.alias}` at ${finding.location} is a source-declared typealias that " +
                    "does not resolve to a supported Compose annotation identity.",
            )
        }
        appendLine()
        append(
            "Use canonical Compose annotation imports instead: `androidx.compose.runtime.Composable` " +
                "and `androidx.compose.ui.tooling.preview.Preview` (or " +
                "`org.jetbrains.compose.ui.tooling.preview.Preview`).",
        )
    }

    /**
     * Reports the two blocked wiring patterns with a fix for each.
     *
     * The failure has to be fixable from the message alone, so it names the accepted pattern and the
     * documented file-level opt-out instead of pointing at the documentation.
     */
    private fun diSection(issues: List<DiIssue>): String = buildString {
        appendLine(
            "Weft dependency-injection verification failed: ${issues.size} wiring " +
                "finding(s) in the scanned sources.",
        )
        issues.forEach { issue ->
            appendLine()
            when (issue.kind) {
                DiIssueKind.MANUAL_KOIN_DSL -> {
                    appendLine(
                        "- ${issue.location} builds the graph with the Koin DSL " +
                            "(`module { ... }` / `startKoin { modules(module { ... }) }`).",
                    )
                    appendLine(
                        "  Declare `@Module @ComponentScan @Configuration` classes with `@Single` and " +
                            "`@Factory` definitions instead; the Koin Compiler Plugin assembles them.",
                    )
                }

                DiIssueKind.MANUAL_WEFT_INSTALL -> {
                    appendLine(
                        "- ${issue.location} creates the Weft runtime with `Weft { install(...) }`.",
                    )
                    appendLine(
                        "  Build it from capability contributions instead: " +
                            "`@Single fun weft(contributions: List<WeftContribution>): Weft = " +
                            "Weft(contributions)`, or `Weft(getAll<WeftContribution>())`.",
                    )
                }
                else -> Unit
            }
        }
        appendLine()
        append(
            "When the configuration genuinely exists only at runtime, keep it and record the reason on " +
                "its own line: `// WEFT_ALLOW_MANUAL_KOIN_DSL: <reason>` or " +
                "`// WEFT_ALLOW_MANUAL_WEFT_INSTALL: <reason>`. The marker is a file-level opt-out and " +
                "needs a written reason.",
        )
    }

    private fun sharedBindingSection(issues: List<DiIssue>): String = buildString {
        appendLine(
            "Weft dependency-injection verification failed: ${issues.size} definitions share one " +
                "unqualified binding, so Koin keeps only the last one.",
        )
        issues.forEach { issue ->
            appendLine()
            append("- `${issueName(issue)}` at ${issue.location} returns `${issue.type}` without a qualifier")
            if (issue.others.isNotEmpty()) append("; it collides with ${issue.others.joinToString(", ")}")
            appendLine(".")
        }
        appendLine()
        appendLine(
            "Give each contribution its own concrete type and expose the shared type with " +
                "`@Single(binds = [WeftContribution::class]) fun gpsContribution(): GpsWeftContribution`; " +
                "or keep one definition and merge the capability modules with " +
                "`@Module(includes = [GpsKoinModule::class, ...])`; or add `@Named(\"gps\")` when the type really is one slot.",
        )
        appendLine(
            "Koin's compile-time graph check does not catch this; the app fails at first use with " +
                "`MissingWeftPluginException`.",
        )
        append("Allow an intentional shared binding with `// ${WeftDiAnalyzer.ALLOW_SHARED_BINDING}: <reason>`.")
    }

    private fun detachedContributionSection(issues: List<DiIssue>): String = buildString {
        val type = issues.firstOrNull()?.type ?: "WeftContribution"
        appendLine(
            "Weft dependency-injection verification failed: ${issues.size} contribution(s) are not " +
                "reachable through `getAll<$type>()`.",
        )
        issues.forEach { issue ->
            appendLine()
            appendLine("- `${issueName(issue)}` at ${issue.location} provides `${issue.type}` outside the aggregate binding.")
            appendLine(
                "  Add `binds = [${issue.type}::class]`, register the module with `@Module(includes = [...])`, " +
                    "or aggregate the concrete types explicitly in the composition root.",
            )
        }
        appendLine()
        append("Allow an intentional detached contribution with `// ${WeftDiAnalyzer.ALLOW_DETACHED_CONTRIBUTION}: <reason>`.")
    }

    private fun issueName(issue: DiIssue): String =
        issue.name ?: issue.type ?: "definition"

    /**
     * Reports a second design-system installation with the `file:line` of each rejected site.
     *
     * Every design system installs under `WeftDesignSystem`, so the runtime would fail with
     * `DuplicateWeftPluginException`; the offline scan names both installations so the choice is
     * visible before the build runs.
     */
    private fun designSystemSection(analysis: WeftAnalysis): String = buildString {
        val rejected = analysis.duplicateDesignSystemInstalls
        appendLine(
            "Weft design-system verification failed: ${rejected.size + 1} design systems are " +
                "installed, but a runtime allows exactly one.",
        )
        appendLine()
        val first = analysis.designSystemInstall
            ?: analysis.installs
                .filter { it.capabilityType == CapabilityRegistry.DESIGN_SYSTEM_TYPE }
                .plus(rejected)
                .minWithOrNull(compareBy({ it.location.path }, { it.location.line }))
        val firstLocation = first?.location ?: analysis.installedTypes[CapabilityRegistry.DESIGN_SYSTEM_TYPE]
        appendLine(
            "- The first installation is accepted" +
                (first?.let { " (`install(${it.symbol})` at ${it.location})" } ?: firstLocation?.let { " at $it" }.orEmpty()) +
                "; these are rejected:",
        )
        rejected.forEach { site ->
            appendLine("  - `install(${site.symbol})` at ${site.location}")
        }
        appendLine()
        append(
            "Keep exactly one design system: `MontageDesignSystem` (default), " +
                "`Material3DesignSystem`, or `MiuixDesignSystem`. Installing two also fails at " +
                "runtime with `DuplicateWeftPluginException`.",
        )
    }

    /**
     * Reports each finding by category and `file:line` only.
     *
     * The message is the plugin's most public output, so it deliberately repeats no value: not the
     * token, not a prefix, and not the decoded JWT payload beyond the role it is rejected for.
     */
    private fun secretSection(analysis: WeftAnalysis): String = buildString {
        appendLine(
            "Weft secret verification failed: ${analysis.secretIssues.size} sensitive " +
                "value${if (analysis.secretIssues.size == 1) " was" else "s were"} found in " +
                "client code.",
        )
        analysis.secretIssues.forEach { issue ->
            appendLine()
            when {
                issue.property != null -> appendLine(
                    "- ${issue.location} sets `${issue.property}` in an `install(...)` block " +
                        "(${issue.rule.label}).",
                )

                else -> appendLine("- ${issue.location}: ${issue.rule.label}.")
            }
        }
        appendLine()
        append(SecretRules.GUIDANCE)
    }

    private fun installedSummary(analysis: WeftAnalysis): String {
        if (analysis.installedTypes.isEmpty()) {
            return "No Weft plugin types are installed in the scanned sources."
        }
        val installed = analysis.installedTypes.entries.joinToString(", ") { (type, location) ->
            if (location == null) type else "$type (install at $location)"
        }
        return "Installed plugin types: $installed."
    }
    /**
     * Reports why a module cannot use its `AGENTS.md` as a landmark.
     *
     * The message names the module and every missing part, then restates the contract, because the
     * failure has to be fixable by the agent that hit it without opening this documentation.
     */
    fun moduleAgents(modulePath: String, moduleDirectory: String, problems: List<String>): String = buildString {
        val location = if (moduleDirectory.isBlank()) "this build" else moduleDirectory
        appendLine(
            "Weft module AGENTS.md verification failed for `$modulePath` ($location): " +
                "${problems.size} issue${if (problems.size == 1) "" else "s"} in the module landmark.",
        )
        problems.forEach { problem ->
            appendLine()
            appendLine("- $problem")
        }
        appendLine()
        appendLine(
            "Every Weft-managed module keeps its own hierarchical AGENTS.md so an agent reads one module's map " +
                "instead of the whole repository, which is what keeps its context and tokens on the work.",
        )
        append(
            "The document names the module in its `# ` title and covers its role, its entry points and public API, " +
                "its dependencies and hierarchy (a working relative link to the parent AGENTS.md counts), the rules " +
                "that hold inside the module, and how to verify it.",
        )
    }

    /**
     * Reports why a module's declared platform targets failed verification.
     *
     * Each problem names the module, target, and required fix so the failure can be resolved
     * without consulting external documentation.
     */
    fun targets(modulePath: String, moduleDirectory: String, problems: List<String>): String = buildString {
        val location = if (moduleDirectory.isBlank()) "this build" else moduleDirectory
        appendLine(
            "Weft target verification failed for `$modulePath` ($location): " +
                "${problems.size} issue${if (problems.size == 1) "" else "s"} in the declared targets.",
        )
        problems.forEach { problem ->
            appendLine()
            appendLine("- $problem")
        }
        appendLine()
        append(
            "Declare supported targets (`android`, `ios`, `desktop`, `wasm`; aliases `jvm`, `web`) with matching " +
                "`weft.target-*` conventions, platform source sets, target-scoped HTTP engines, and AGENTS.md coverage.",
        )
    }

    /** The successful-run summary: what the scan covered, without reproducing any source. */
    fun verificationSummary(fileCount: Int, analysis: WeftAnalysis): String =
        "Weft plugins verified in $fileCount file(s): " +
            "${analysis.installs.size} install(s), ${analysis.lookups.size} lookup(s), " +
            "${analysis.composableCount} composable(s), ${analysis.previewCount} preview(s)."
}

/** Renders the health-check report of one `verifyWeftHealth` run. */
internal object HealthCheckReport {
    fun summary(results: List<Pair<String, String>>): String = buildString {
        appendLine("Weft health checks:")
        results.forEach { (name, status) -> appendLine("  $name → $status") }
    }
}
