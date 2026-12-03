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
import run.thespot.weft.gradle.analysis.DependencyWhitelist

/**
 * Fails when a dependency declared directly in this module is not on the Weft allowlist, when the
 * module declares more than one design system, or when it declares Compose UI without one.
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
