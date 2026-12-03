package run.thespot.weft.gradle.analysis

/**
 * Configuration that lets a build describe what the scanner cannot see in source.
 *
 * @param installedTypes plugin types provided by dependencies, so a `get<T>()` for a capability
 *   installed in another module still resolves.
 * @param pluginTypes plugin symbol to plugin type, for plugins declared outside the scanned sources.
 * @param lookupReceivers expressions whose `.get<T>()` counts as a Weft lookup. Any other
 *   `.get<T>()`, such as a map read, is ignored.
 * @param allowedCredentialValues literal values accepted in credential properties even though they
 *   look like placeholders, for example a documented demo key used by a sample app.
 */
internal data class WeftAnalysisOptions(
    val installedTypes: Set<String> = emptySet(),
    val pluginTypes: Map<String, String> = emptyMap(),
    val lookupReceivers: Set<String> = setOf("weft", "LocalWeft.current"),
    val allowedCredentialValues: Set<String> = emptySet(),
)

/** Everything the offline checks need from a project's sources. */
internal class WeftAnalysis(
    val installedTypes: Map<String, SourceLocation?>,
    val installs: List<InstallSite>,
    val lookups: List<LookupSite>,
    val missingLookups: List<LookupSite>,
    val credentialIssues: List<CredentialIssue>,
    val secretIssues: List<SecretIssue>,
    val healthChecks: List<DeclaredHealthCheck>,
    val composableCount: Int,
    val previewCount: Int,
    val missingPreviews: List<MissingPreview>,
    val unsupportedAnnotationAliases: List<UnsupportedAnnotationAlias>,
    val diIssues: List<DiIssue>,
    val duplicateDesignSystemInstalls: List<InstallSite>,
    /** The one accepted design-system installation, when the scan found any. */
    val designSystemInstall: InstallSite? = null,
) {
    val isValid: Boolean
        get() = missingLookups.isEmpty() && credentialIssues.isEmpty() &&
            secretIssues.isEmpty() && missingPreviews.isEmpty() &&
            unsupportedAnnotationAliases.isEmpty() && diIssues.isEmpty() &&
            duplicateDesignSystemInstalls.isEmpty()
}

/**
 * Combines every scanned file into one picture of what the project installs and what it resolves.
 *
 * The checks are intentionally conservative. A plugin symbol that cannot be tied to a declaration is
 * reported as unresolved rather than assumed missing, because the declaration may live in a
 * dependency; a build fixes that by listing the symbol in `weft { pluginTypes { ... } }`. The offline
 * scan also rejects hand-written Koin DSL modules and app-owned `Weft { install(...) }` factories.
 */
internal class WeftPluginAnalyzer(private val options: WeftAnalysisOptions) {
    fun analyze(files: List<KotlinSourceFile>): WeftAnalysis {
        val parsed = files.map { WeftSourceParser(it).parse() }
        val declarations = parsed.flatMap { it.declarations }.associateBy { it.name }

        val installs = parsed.flatMap { it.installs }.map { site ->
            site.copy(
                capabilityType = site.capabilityType
                    ?: declarations[site.symbol]?.capabilityType
                    ?: options.pluginTypes[site.symbol],
            )
        }

        val installedTypes = linkedMapOf<String, SourceLocation?>()
        options.installedTypes.forEach { installedTypes[it] = null }
        installs.forEach { site -> site.capabilityType?.let { installedTypes.putIfAbsent(it, site.location) } }

        // References to a known contribution or module are treated as registrations. The scanner
        // cannot prove that the definition reaches Weft(...), so the app startup smoke test remains
        // the runtime guarantee.
        val artifactSites = capabilityArtifactSites(files, parsed)
        artifactSites.forEach { site ->
            site.capabilityType?.let { installedTypes.putIfAbsent(it, site.location) }
        }

        val receiverMatches: (String) -> Boolean = { receiver ->
            options.lookupReceivers.any { lookupReceiver ->
                receiver == lookupReceiver || receiver.endsWith(".$lookupReceiver")
            }
        }
        val lookups = (parsed.flatMap { it.lookups } + parsed.flatMap { file ->
            file.pluginLookups.filterNot { it.optional }.map { lookup ->
                LookupSite(lookup.type, lookup.receiver, lookup.location)
            }
        }).filter { receiverMatches(it.receiver) }
        val missingLookups = lookups.filter { it.type !in installedTypes }

        val credentialIssues = installs.flatMap { site ->
            site.literals.mapNotNull { (property, literal) ->
                if (literal.hasInterpolation || !CredentialRule.isCredentialProperty(property)) return@mapNotNull null
                if (literal.value in options.allowedCredentialValues) return@mapNotNull null
                val kind = when {
                    literal.value.isBlank() -> CredentialIssueKind.EMPTY
                    CredentialRule.isPlaceholder(literal.value) -> CredentialIssueKind.PLACEHOLDER
                    else -> null
                } ?: return@mapNotNull null
                CredentialIssue(
                    plugin = site.symbol,
                    property = property,
                    value = literal.value,
                    kind = kind,
                    location = site.literalLocations[property] ?: site.location,
                )
            }
        }

        val declaredChecks = parsed.flatMap { it.healthChecks }
        val detectedChecks = detectedHealthChecks(installs)
        val secretIssues = parsed.flatMap { it.secretIssues }
            .distinctBy { it.rule to it.location.path to it.location.line to it.property }
        val previews = analyzePreviews(parsed)
        val diIssues = WeftDiAnalyzer.analyze(files)
        // Every design system installs under the same plugin type, so a second installation is a
        // configuration Weft rejects at runtime; the offline scan reports it before that build runs.
        val designSystemSites = installs.filter { it.capabilityType == CapabilityRegistry.DESIGN_SYSTEM_TYPE } +
            artifactSites
                .filter { it.capabilityType == CapabilityRegistry.DESIGN_SYSTEM_TYPE }
                .distinctBy { it.symbol }
        val sortedDesignSystemSites = designSystemSites
            .sortedWith(compareBy({ it.location.path }, { it.location.line }))
        val duplicateDesignSystems = sortedDesignSystemSites
            .drop(1)

        return WeftAnalysis(
            installedTypes = installedTypes,
            installs = installs,
            lookups = lookups,
            missingLookups = missingLookups,
            credentialIssues = credentialIssues,
            secretIssues = secretIssues,
            healthChecks = (declaredChecks + detectedChecks).distinctBy { it.name to it.url },
            composableCount = previews.composableCount,
            previewCount = previews.previewCount,
            missingPreviews = previews.missing,
            unsupportedAnnotationAliases = previews.unsupportedAliases,
            diIssues = diIssues,
            duplicateDesignSystemInstalls = duplicateDesignSystems,
            designSystemInstall = sortedDesignSystemSites.firstOrNull(),
        )
    }

    /**
     * Computes Compose preview coverage from the structural function model.
     *
     * Every concrete composable is preview-required unless it carries a valid function-level
     * suppression. Coverage comes from the composable itself carrying `@Preview`, or from a scanned
     * `@Preview @Composable` function that directly calls the target through an unambiguous
     * unqualified name resolved by same-package visibility or a direct explicit import.
     */
    private fun analyzePreviews(files: List<ParsedFile>): PreviewAnalysis {
        val contexts = files.map { FileContext(it) }
        val resolver = ComposeAnnotationResolver(contexts)
        val entries = files.mapIndexed { index, file ->
            val context = contexts[index]
            file.functions.map { function ->
                FunctionEntry(
                    declaration = function,
                    context = context,
                    kinds = function.annotations.map { annotation -> resolver.classify(annotation.name, context) },
                )
            }
        }.flatten()
        val functionsByName = entries.groupBy { it.declaration.name }

        val unsupported = entries.asSequence()
            .flatMap { entry ->
                entry.declaration.annotations.zip(entry.kinds).asSequence()
                    .filter { (_, kind) -> kind == AnnotationKind.UNSUPPORTED_ALIAS }
                    .map { (annotation, _) -> UnsupportedAnnotationAlias(annotation.name, annotation.location) }
            }
            .distinctBy { it.alias to it.location.path to it.location.line }
            .sortedWith(compareBy({ it.location.path }, { it.location.line }, { it.alias }))
            .toList()

        val composables = entries.filter {
            it.declaration.isConcrete && AnnotationKind.COMPOSABLE in it.kinds
        }
        val previews = composables.filter { AnnotationKind.PREVIEW in it.kinds }

        val missing = composables.asSequence()
            .filter { target ->
                AnnotationKind.PREVIEW !in target.kinds &&
                    !target.declaration.isSuppressed &&
                    previews.none { preview -> previewCovers(preview, target, functionsByName) }
            }
            .map { MissingPreview(it.declaration.name, it.declaration.location) }
            .distinctBy { it.name to it.location.path to it.location.line }
            .sortedWith(compareBy({ it.location.path }, { it.location.line }, { it.name }))
            .toList()

        return PreviewAnalysis(
            composableCount = composables.size,
            previewCount = previews.size,
            missing = missing,
            unsupportedAliases = unsupported,
        )
    }

    private fun previewCovers(
        preview: FunctionEntry,
        target: FunctionEntry,
        functionsByName: Map<String, List<FunctionEntry>>,
    ): Boolean = preview.declaration.calls.any { call ->
        !call.isQualified && callCovers(call.name, preview.context, target.declaration, functionsByName)
    }

    private fun callCovers(
        name: String,
        context: FileContext,
        target: FunctionDeclaration,
        functionsByName: Map<String, List<FunctionEntry>>,
    ): Boolean {
        val candidates = functionsByName[name] ?: return false
        if (candidates.size != 1) return false
        if (candidates.single().declaration !== target) return false

        val imported = context.uniqueImport(name)
        val targetName = qualifiedName(target.packageName, name)
        return if (target.packageName == context.file.packageName) {
            !context.hasAmbiguousImport(name) &&
                (imported == null || (imported.alias == null && imported.qualifiedName == targetName))
        } else {
            imported != null && imported.alias == null && imported.qualifiedName == targetName
        }
    }

    /**
     * Derives probes from credentials written in an `install(...)` block.
     *
     * A capability library reports its own probes through `WeftPlugin.healthCheck`, but a build also
     * writes the provider's URL or key directly in the install block, so the same endpoint can be
     * derived from those literals without running application code.
     */
    private fun detectedHealthChecks(installs: List<InstallSite>): List<DeclaredHealthCheck> {
        val checks = mutableListOf<DeclaredHealthCheck>()
        for (install in installs) {
            val literals = install.literals.filterValues { !it.hasInterpolation }
            fun value(vararg names: String): String? = names.firstNotNullOfOrNull { literals[it]?.value }
            fun location(vararg names: String): SourceLocation =
                names.firstNotNullOfOrNull { install.literalLocations[it] } ?: install.location

            val hint = "${install.symbol} ${install.capabilityType.orEmpty()}".lowercase()

            value("healthCheckUrl", "healthUrl")?.let { url ->
                checks += DeclaredHealthCheck(
                    name = "${install.symbol}-health",
                    url = url,
                    headers = emptyMap(),
                    method = "GET",
                    origin = "install(${install.symbol})",
                    location = location("healthCheckUrl", "healthUrl"),
                )
            }

            val projectUrl = value("url", "baseUrl", "projectUrl", "supabaseUrl")
            val anonKey = value("anonKey", "anon_key", "anonkey")
            if (projectUrl != null && anonKey != null) {
                checks += DeclaredHealthCheck(
                    name = "supabase-auth",
                    url = projectUrl.trimEnd('/') + "/auth/v1/health",
                    headers = mapOf("apikey" to anonKey),
                    method = "GET",
                    origin = "install(${install.symbol})",
                    location = location("anonKey", "anon_key"),
                )
            }

            if ("kakao" in hint) {
                value("restApiKey", "apiKey", "appKey")?.let { key ->
                    checks += DeclaredHealthCheck(
                        name = "kakao-local-api",
                        url = KAKAO_LOCAL_API_PROBE,
                        headers = mapOf("Authorization" to "KakaoAK $key"),
                        method = "GET",
                        origin = "install(${install.symbol})",
                        location = location("restApiKey", "apiKey", "appKey"),
                    )
                }
            }
        }
        return checks
    }

    private companion object {
        /** A Kakao Local API search that answers 200 only for a valid REST API key. */
        const val KAKAO_LOCAL_API_PROBE =
            "https://dapi.kakao.com/v2/local/search/address.json?query=%EC%84%9C%EC%9A%B8"
        val IMPORT_LINE_REGEX = Regex("(?m)^[ \t]*import\b.*$")
    }

    /**
     * Finds references to registered capability contribution and module types.
     *
     * This is deliberately conservative: a reference counts as registration, but the scanner
     * cannot prove that the definition reaches `Weft(...)`. The app startup smoke test remains the
     * runtime guarantee.
     */
    private fun capabilityArtifactSites(
        files: List<KotlinSourceFile>,
        parsed: List<ParsedFile>,
    ): List<InstallSite> {
        val firstByArtifact = linkedMapOf<String, InstallSite>()
        files.forEachIndexed { index, file ->
            val cleanWithoutImports = file.clean.replace(IMPORT_LINE_REGEX) { match ->
                match.value.map { character -> if (character == '\n') '\n' else ' ' }.joinToString("")
            }
            CapabilityRegistry.artifactPlugins.keys.forEach { artifact ->
                val regex = Regex("\\b${Regex.escape(artifact)}\\b")
                regex.find(cleanWithoutImports)?.let { match ->
                    firstByArtifact.putIfAbsent(
                        artifact,
                        InstallSite(
                            symbol = artifact,
                            location = file.locationAt(match.range.first),
                            capabilityType = CapabilityRegistry.pluginType(artifact),
                            literals = emptyMap(),
                            literalLocations = emptyMap(),
                        ),
                    )
                }
            }

            parsed[index].koinDefinitions.forEach { definition ->
                val referencedTypes = buildList {
                    definition.bindType?.let(::add)
                    addAll(definition.binds)
                    addAll(definition.supertypes)
                    definition.parameters.forEach { addAll(it.arguments) }
                }
                referencedTypes.forEach { artifact ->
                    if (CapabilityRegistry.pluginType(artifact) != null) {
                        firstByArtifact.putIfAbsent(
                            artifact,
                            InstallSite(
                                symbol = artifact,
                                location = definition.location,
                                capabilityType = CapabilityRegistry.pluginType(artifact),
                                literals = emptyMap(),
                                literalLocations = emptyMap(),
                            ),
                        )
                    }
                }
            }
        }
        return firstByArtifact.values.sortedWith(
            compareBy({ it.location.path }, { it.location.line }, { it.location.column }),
        )
    }

}

/** One function with the file context and Compose annotation classes resolved for it. */
private class FunctionEntry(
    val declaration: FunctionDeclaration,
    val context: FileContext,
    val kinds: List<AnnotationKind>,
)

/** The preview part of an analysis result. */
private class PreviewAnalysis(
    val composableCount: Int,
    val previewCount: Int,
    val missing: List<MissingPreview>,
    val unsupportedAliases: List<UnsupportedAnnotationAlias>,
)

/** One scanned file's imports, indexed by the simple name they introduce. */
private class FileContext(val file: ParsedFile) {
    private val directImports: Map<String, List<SourceImport>> = file.imports
        .filterNot { it.isWildcard }
        .groupBy { it.alias ?: it.qualifiedName.substringAfterLast('.') }

    fun uniqueImport(simpleName: String): SourceImport? = directImports[simpleName]?.singleOrNull()

    fun hasAmbiguousImport(simpleName: String): Boolean = directImports[simpleName].orEmpty().size > 1
}

/** Resolves annotation spellings to the Compose identities the rule recognizes. */
private class ComposeAnnotationResolver(contexts: List<FileContext>) {
    private val aliases: Map<String, AliasEntry> = contexts
        .flatMap { context ->
            context.file.typeAliases.map { alias ->
                qualifiedName(alias.packageName, alias.name) to AliasEntry(alias, context)
            }
        }
        .toMap()

    private val declaredTypes: Set<String> = contexts
        .flatMap { context ->
            context.file.declaredTypes.map { type -> qualifiedName(type.packageName, type.name) }
        }
        .toSet()

    fun classify(name: String, context: FileContext): AnnotationKind {
        canonicalKind(name)?.let { return it }
        if ('.' in name) return AnnotationKind.NON_COMPOSE

        context.uniqueImport(name)?.let { imported ->
            return resolveImportedAlias(imported, mutableSetOf())
        }
        if (context.hasAmbiguousImport(name)) return AnnotationKind.NON_COMPOSE

        val alias = aliases[qualifiedName(context.file.packageName, name)] ?: return AnnotationKind.NON_COMPOSE
        return resolveAlias(alias, mutableSetOf())
    }

    private fun resolveAlias(entry: AliasEntry, seen: MutableSet<String>): AnnotationKind {
        val key = qualifiedName(entry.alias.packageName, entry.alias.name)
        if (!seen.add(key)) return AnnotationKind.UNSUPPORTED_ALIAS

        val target = entry.alias.target
        canonicalKind(target)?.let { return it }
        aliases[target]?.let { return resolveAlias(it, seen) }
        if ('.' in target) return AnnotationKind.NON_COMPOSE

        entry.context.uniqueImport(target)?.let { imported ->
            return resolveImportedAlias(imported, seen)
        }
        if (entry.context.hasAmbiguousImport(target)) return AnnotationKind.NON_COMPOSE

        aliases[qualifiedName(entry.alias.packageName, target)]?.let { next ->
            return resolveAlias(next, seen)
        }
        if (qualifiedName(entry.alias.packageName, target) in declaredTypes) {
            return AnnotationKind.NON_COMPOSE
        }
        return AnnotationKind.UNSUPPORTED_ALIAS
    }

    private fun resolveImportedAlias(imported: SourceImport, seen: MutableSet<String>): AnnotationKind =
        canonicalKind(imported.qualifiedName)
            ?: aliases[imported.qualifiedName]?.let { resolveAlias(it, seen) }
            ?: AnnotationKind.NON_COMPOSE

    private fun canonicalKind(name: String): AnnotationKind? = when (name) {
        "androidx.compose.runtime.Composable" -> AnnotationKind.COMPOSABLE
        "androidx.compose.ui.tooling.preview.Preview",
        "org.jetbrains.compose.ui.tooling.preview.Preview",
        -> AnnotationKind.PREVIEW

        else -> null
    }

    private class AliasEntry(val alias: SourceTypeAlias, val context: FileContext)
}

/** How a function annotation resolves against the Compose identities the rule recognizes. */
private enum class AnnotationKind {
    COMPOSABLE,
    PREVIEW,
    NON_COMPOSE,
    UNSUPPORTED_ALIAS,
}

private fun qualifiedName(packageName: String, name: String): String =
    if (packageName.isEmpty()) name else "$packageName.$name"

/** Which properties hold a credential, and which literal values are clearly not one. */
internal object CredentialRule {
    private val credentialSuffixes = listOf(
        "apikey",
        "anonkey",
        "appkey",
        "restapikey",
        "restkey",
        "nativekey",
        "jskey",
        "clientsecret",
        "clientid",
        "secret",
        "token",
        "password",
        "passwd",
        "key",
        "url",
        "uri",
        "endpoint",
        "baseurl",
        "healthurl",
        "healthcheckurl",
    )

    private val placeholderMarkers = listOf(
        "todo",
        "tbd",
        "fixme",
        "changeme",
        "change-me",
        "change_me",
        "placeholder",
        "your_",
        "your-",
        "<your",
        "example",
        "sample",
        "dummy",
        "insert_",
        "replace_",
        "xxx",
    )

    fun isCredentialProperty(property: String): Boolean {
        val normalized = property.lowercase().replace("_", "").replace("-", "")
        return credentialSuffixes.any { normalized == it || normalized.endsWith(it) }
    }

    fun isPlaceholder(value: String): Boolean {
        val lower = value.trim().lowercase()
        if (lower.isEmpty()) return true
        return placeholderMarkers.any { lower.contains(it) }
    }
}
