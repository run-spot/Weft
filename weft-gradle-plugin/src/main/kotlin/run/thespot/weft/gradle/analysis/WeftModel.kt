package run.thespot.weft.gradle.analysis

/** A `WeftPlugin` implementation found in the scanned sources. */
internal data class PluginDeclaration(
    val name: String,
    val capabilityType: String?,
    val location: SourceLocation,
)

/**
 * An `install(...)` call, with the string literals written in its configuration block.
 *
 * [capabilityType] is the plugin type the installed symbol provides, resolved from the declaration
 * in the same source set or from the build's configured plugin types.
 */
internal data class InstallSite(
    val symbol: String,
    val location: SourceLocation,
    val capabilityType: String?,
    val literals: Map<String, StringLiteral>,
    val literalLocations: Map<String, SourceLocation>,
)

/** A `.get<T>()` call that resolves a required capability. */
internal data class LookupSite(
    val type: String,
    val receiver: String,
    val location: SourceLocation,
)

internal enum class KoinDefinitionKind { FUNCTION, CLASS }

/** A Koin Annotations definition: an annotated factory function or an annotated class. */
internal data class KoinDefinition(
    val name: String,
    val kind: KoinDefinitionKind,
    /** Simple name of the declared return type (function) or of the class itself. */
    val bindType: String?,
    /** Simple names of annotations written on the definition, e.g. "Single", "Named". */
    val annotationNames: List<String>,
    /** Non-null when qualified: the @Named argument value or the qualifier annotation's name. */
    val qualifier: String?,
    /** Simple names named by `binds = [...]`. */
    val binds: List<String>,
    /** Simple names of a class's supertypes; empty for functions. */
    val supertypes: List<String>,
    val parameters: List<KoinParameter>,
    val location: SourceLocation,
)

/** One declared parameter type split into its outer name and generic arguments. */
internal data class KoinParameter(val name: String, val arguments: List<String>)

/** A `weft.get(X::class)` / `weft.getOrNull(X::class)` plugin resolution. */
internal data class PluginLookupSite(
    val type: String,
    val receiver: String,
    val optional: Boolean,
    val location: SourceLocation,
)

/** A credential configured as an empty or placeholder value. */
internal data class CredentialIssue(
    val plugin: String,
    val property: String,
    val value: String,
    val kind: CredentialIssueKind,
    val location: SourceLocation,
)

internal enum class CredentialIssueKind { EMPTY, PLACEHOLDER }

/** A health check collected from module code or from the build's `weft { healthCheck { ... } }` DSL. */
internal data class DeclaredHealthCheck(
    val name: String,
    val url: String,
    val headers: Map<String, String>,
    val method: String,
    val origin: String,
    val location: SourceLocation?,
)

/** One import visible to the compiler-independent source scanner. */
internal data class SourceImport(
    val qualifiedName: String,
    val alias: String? = null,
    val isWildcard: Boolean = false,
)

/** A source-declared alias; [target] is retained raw for cross-file resolution by the analyzer. */
internal data class SourceTypeAlias(
    val name: String,
    val target: String,
    val packageName: String,
    val location: SourceLocation,
)

/** A class or interface declared in the scanned tree, used to resolve source typealias chains. */
internal data class SourceDeclaredType(
    val name: String,
    val packageName: String,
)

/** A concrete composable that no scanned preview covers. */
internal data class MissingPreview(
    val name: String,
    val location: SourceLocation,
)

/** A source-declared annotation typealias the scanner cannot resolve to a Compose identity. */
internal data class UnsupportedAnnotationAlias(
    val alias: String,
    val location: SourceLocation,
)

/** An annotation written in the function declaration prefix, before import/typealias resolution. */
internal data class FunctionAnnotation(
    val name: String,
    val location: SourceLocation,
)

/** An unqualified or qualified direct call found in a concrete function body. */
internal data class FunctionCallSite(
    val name: String,
    val isQualified: Boolean,
    val location: SourceLocation,
)

/** A structural function declaration from a scanned Kotlin file. */
internal data class FunctionDeclaration(
    val name: String,
    val location: SourceLocation,
    val packageName: String,
    val ownerPath: List<String>,
    val isConcrete: Boolean,
    val isSuppressed: Boolean,
    val annotations: List<FunctionAnnotation>,
    val calls: List<FunctionCallSite>,
)

/** Everything one file contributes to the analysis. */
internal data class ParsedFile(
    val packageName: String = "",
    val declarations: List<PluginDeclaration> = emptyList(),
    val installs: List<InstallSite> = emptyList(),
    val lookups: List<LookupSite> = emptyList(),
    val healthChecks: List<DeclaredHealthCheck> = emptyList(),
    val secretIssues: List<SecretIssue> = emptyList(),
    val functions: List<FunctionDeclaration> = emptyList(),
    val imports: List<SourceImport> = emptyList(),
    val typeAliases: List<SourceTypeAlias> = emptyList(),
    val declaredTypes: List<SourceDeclaredType> = emptyList(),
    val koinDefinitions: List<KoinDefinition> = emptyList(),
    val pluginLookups: List<PluginLookupSite> = emptyList(),
)
