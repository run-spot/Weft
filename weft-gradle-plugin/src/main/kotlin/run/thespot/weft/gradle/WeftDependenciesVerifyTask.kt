package run.thespot.weft.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import run.thespot.weft.gradle.analysis.ComposeResourcesVersion
import run.thespot.weft.gradle.analysis.DependencyWhitelist

/**
 * Fails when a dependency declared directly in this module is not on the Weft allowlist, when the
 * module declares more than one design system, when it declares Compose UI without one, or when it
 * declares a Compose Resources reader older than the version the Web target needs.
 *
 * Only declared external modules and project dependencies are inspected: a file dependency has no
 * Maven coordinate, and approved libraries may bring any transitive dependency their API needs. Test
 * source sets are skipped because they do not ship with the app.
 *
 * A design-system leaf (`:weft-designsystem:*`) is the one place an underlying UI library is allowed;
 * it skips the forbidden-UI and single-design-system rules and is checked by its own compile and
 * tests instead.
 */
@DisableCachingByDefault(because = "The offline dependency scan only reports findings and produces no reusable outputs.")
public abstract class WeftDependenciesVerifyTask : DefaultTask() {
    /** Declared dependencies as `configuration|group:name`, collected while the project is configured. */
    @get:Input
    public abstract val declaredDependencies: ListProperty<String>

    /** Project dependencies as `configuration|:path`, collected while the project is configured. */
    @get:Input
    public abstract val declaredProjectDependencies: ListProperty<String>

    /** Whether this module is a `:weft-designsystem:*` leaf. */
    @get:Input
    public abstract val designSystemModule: Property<Boolean>

    /** Groups (and dotted children, or `*` patterns) that are approved. */
    @get:Input
    public abstract val allowedDependencyGroups: SetProperty<String>

    /** Exact `group:name` modules approved in addition to the allowed groups. */
    @get:Input
    public abstract val allowedDependencies: SetProperty<String>

    /** Whether a module declaring Compose UI artifacts must directly declare one Weft design system. */
    @get:Input
    public abstract val requireDesignSystemForComposeUi: Property<Boolean>

    /**
     * Declared dependencies that carry a version, as `configuration|group:name@version`.
     *
     * Kept apart from [declaredDependencies] so the allowlist keeps matching on `group:name` while the
     * Compose Resources rule can name the version it rejects.
     */
    @get:Input
    public abstract val declaredDependencyVersions: ListProperty<String>

    /**
     * Lowest Compose Resources version this build accepts; empty turns the rule off.
     *
     * The default is the version the design-system leaves declare, so an app cannot silently pull the
     * 1.10 reader whose `wasmExports` dereference blanks a Kotlin 2.5.0 Web page.
     */
    @get:Input
    public abstract val minimumComposeResourcesVersion: Property<String>

    @TaskAction
    public fun verify() {
        val groups = allowedDependencyGroups.get()
        val modules = allowedDependencies.get()
        val usages = declaredDependencies.get().mapNotNull { entry ->
            val separator = entry.indexOf('|')
            if (separator <= 0) return@mapNotNull null
            val configuration = entry.substring(0, separator)
            val coordinate = entry.substring(separator + 1)
            val colon = coordinate.indexOf(':')
            if (colon <= 0) return@mapNotNull null
            DependencyWhitelist.Usage(
                configuration = configuration,
                group = coordinate.substring(0, colon),
                name = coordinate.substring(colon + 1),
            )
        }
        val projectPaths = declaredProjectDependencies.get().mapNotNull { entry ->
            val separator = entry.indexOf('|')
            if (separator <= 0) return@mapNotNull null
            entry.substring(separator + 1)
        }.distinct()
        val isDesignSystemLeaf = designSystemModule.getOrElse(false)

        if (!isDesignSystemLeaf) {
            val designSystems = usages
                .filter { it.coordinate in DependencyWhitelist.designSystemArtifacts }
                .map { it.coordinate }
                .distinct() +
                projectPaths.filter { it in DependencyWhitelist.designSystemProjectPaths }
            if (designSystems.size > 1) {
                throw GradleException(DependencyWhitelist.designSystemSelectionReport(designSystems))
            }

            val forbidden = usages.filter { DependencyWhitelist.isForbiddenUi(it) && it.coordinate !in modules }
                .distinctBy { it.coordinate to it.configuration }
            if (forbidden.isNotEmpty()) throw GradleException(DependencyWhitelist.uiReport(forbidden))

            val uiUsages = usages.filter { DependencyWhitelist.isComposeUi(it) && it.coordinate !in modules }
            if (requireDesignSystemForComposeUi.get() && uiUsages.isNotEmpty() && designSystems.isEmpty()) {
                throw GradleException(DependencyWhitelist.designSystemRequiredReport(uiUsages))
            }
        }

        val violations = usages.filterNot { DependencyWhitelist.isApproved(it, modules, groups) }
            .distinctBy { it.coordinate to it.configuration }
        if (violations.isNotEmpty()) throw GradleException(DependencyWhitelist.report(violations))

        val minimumResources = minimumComposeResourcesVersion.orNull.orEmpty().trim()
        if (minimumResources.isNotEmpty()) {
            val outdated = declaredDependencyVersions.get()
                .mapNotNull { entry -> parseVersionedUsage(entry) }
                .filter { declared ->
                    DependencyWhitelist.isComposeResources(declared.usage) &&
                        ComposeResourcesVersion.isOlderThan(declared.version, minimumResources)
                }
                .distinctBy { declared -> declared.coordinate to declared.configuration }
            if (outdated.isNotEmpty()) {
                throw GradleException(
                    DependencyWhitelist.composeResourcesVersionReport(outdated, minimumResources),
                )
            }
        }

        logger.lifecycle(
            "Weft dependencies verified: ${usages.size} declared dependenc" +
                "${if (usages.size == 1) "y is" else "ies are"} on the allowlist.",
        )
    }
}

/**
 * Collects the external modules this module declares, tagged with the configuration that holds
 * them.
 *
 * Reading the declaration itself, instead of a resolved graph, keeps the check offline and stable:
 * the answer depends on the build script, not on a repository or a lock file.
 */
internal fun collectDeclaredDependencies(project: Project): List<String> {
    val declared = linkedSetOf<String>()
    for (configuration in project.configurations) {
        if (!isDependencyDeclarationConfiguration(configuration.name)) continue
        for (dependency in configuration.dependencies) {
            if (dependency !is ExternalModuleDependency) continue
            val group = dependency.group.takeIf { it.isNotBlank() } ?: continue
            declared += "${configuration.name}|$group:${dependency.name}"
        }
    }
    return declared.toList()
}

/** Collects this module's project dependencies, so the design-system selection check can see them. */
internal fun collectProjectDependencies(project: Project): List<String> {
    val declared = linkedSetOf<String>()
    for (configuration in project.configurations) {
        if (!isDependencyDeclarationConfiguration(configuration.name)) continue
        for (dependency in configuration.dependencies) {
            if (dependency !is ProjectDependency) continue
            declared += "${configuration.name}|${dependency.path}"
        }
    }
    return declared.toList()
}

/** Parses a `configuration|group:name@version` entry into its parts, or null when it has none. */
internal fun parseVersionedUsage(entry: String): DependencyWhitelist.VersionedUsage? {
    val separator = entry.indexOf('|')
    if (separator <= 0) return null
    val configuration = entry.substring(0, separator)
    val coordinate = entry.substring(separator + 1)
    val versionSeparator = coordinate.lastIndexOf('@')
    if (versionSeparator <= 0) return null
    val version = coordinate.substring(versionSeparator + 1).trim()
    if (version.isEmpty()) return null
    val coordinateOnly = coordinate.substring(0, versionSeparator)
    val colon = coordinateOnly.indexOf(':')
    if (colon <= 0) return null
    return DependencyWhitelist.VersionedUsage(
        configuration = configuration,
        group = coordinateOnly.substring(0, colon),
        name = coordinateOnly.substring(colon + 1),
        version = version,
    )
}

/**
 * Collects the declared dependencies whose version the build script pins, as
 * `configuration|group:name@version`.
 *
 * A platform-managed dependency has no version of its own, so it is left out: the Compose Resources
 * rule judges a version the build states, never one only the resolved graph knows.
 */
internal fun collectDeclaredDependencyVersions(project: Project): List<String> {
    val declared = linkedSetOf<String>()
    for (configuration in project.configurations) {
        if (!isDependencyDeclarationConfiguration(configuration.name)) continue
        for (dependency in configuration.dependencies) {
            if (dependency !is ExternalModuleDependency) continue
            val group = dependency.group.takeIf { it.isNotBlank() } ?: continue
            val version = declaredVersion(dependency) ?: continue
            declared += "${configuration.name}|$group:${dependency.name}@$version"
        }
    }
    return declared.toList()
}

/** The version a dependency declares, whether it is written directly or through a constraint. */
private fun declaredVersion(dependency: ExternalModuleDependency): String? {
    val candidates = listOf(
        dependency.version,
        dependency.versionConstraint.requiredVersion,
        dependency.versionConstraint.preferredVersion,
        dependency.versionConstraint.strictVersion,
    )
    return candidates.firstNotNullOfOrNull { candidate -> candidate?.trim()?.takeIf { it.isNotEmpty() } }
}

/** True for a configuration an app writes a library coordinate into, such as `commonMainApi`. */
internal fun isDependencyDeclarationConfiguration(name: String): Boolean {
    // Test source sets do not ship with the app, so their libraries are outside the allowlist.
    if (name.startsWith("test") || name.startsWith("androidTest") || name.contains("Test")) return false
    return declarationConfigurationNames.any { name == it } ||
        declarationConfigurationSuffixes.any { name.endsWith(it) }
}

private val declarationConfigurationNames = setOf(
    "implementation",
    "api",
    "compileOnly",
    "runtimeOnly",
    "compileOnlyApi",
)

private val declarationConfigurationSuffixes = listOf(
    "Implementation",
    "Api",
    "CompileOnly",
    "RuntimeOnly",
    "CompileOnlyApi",
)
