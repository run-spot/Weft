package run.thespot.weft.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import run.thespot.weft.gradle.analysis.ModuleLandmark
import java.io.File

/**
 * Registers Weft's verification tasks and its `weft { }` extension.
 *
 * ```kotlin
 * plugins {
 *     id("run.thespot.weft.verify")
 * }
 * ```
 *
 * - `verifyWeftPlugins` is offline and runs with `check`: it fails when a required `get<T>()` has no
 *   installed plugin, when an `install(...)` block configures an empty or placeholder credential, or
 *   when client code contains a credential that must not ship (a Supabase `service_role` JWT, a
 *   provider secret token, or a privileged configuration property).
 * - `verifyWeftHealth` is a separate, networked task: it runs every health check the modules and the
 *   build declare, and fails when a credential is blank, rejected, or the endpoint is unreachable.
 * - `verifyWeftDependencies` checks the declared library allowlist and joins `check` once a build
 *   sets `weft { enforceDependencyWhitelist = true }`. It also fails a declared Compose Resources
 *   version older than `weft { minimumComposeResourcesVersion }` (Compose 1.12 by default), because
 *   the older reader dereferences `wasmExports` and blanks a Kotlin 2.5.0 Web page.
 * - `verifyWeftAgents` checks that the module keeps a hierarchical `AGENTS.md` landmark and runs
 *   with `check` unless the module opts out with `weft { requireModuleAgents = false }`.
 * - `verifyWeftTargets` checks the module's declared platform targets, conventions, source sets,
 *   entry points, `AGENTS.md` coverage, and HTTP engine placement, and runs with `check` (skipping
 *   when `weft { targets }` is empty).
  *
 * The offline scan also fails a build that wires the graph with the Koin DSL, enumerates `install(...)` instead of aggregating contributions, declares two unqualified definitions of one shared binding (`WeftContribution`, `WeftNavEntry`), leaves a contribution detached from container aggregation, resolves a plugin type nothing installs, or installs two design systems; each case has a documented reason-marked file-level opt-out.
 */
public class WeftGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("weft", WeftExtension::class.java)
        // A design-system leaf owns its underlying UI library; no other module may declare one.
        if (project.path.startsWith(":weft-designsystem:")) {
            extension.designSystemModule.convention(true)
        }
        val moduleDirectory = moduleDirectory(project)
        val moduleNames = moduleNames(project, moduleDirectory)

        val scannedSources = project.files(extension.sourceDirectories).asFileTree
            .matching { tree ->
                tree.include(extension.sourceIncludes.get())
                tree.exclude(extension.sourceExcludes.get())
            }

        val verifyPlugins = project.tasks.register("verifyWeftPlugins", WeftPluginsVerifyTask::class.java) { task ->
            task.group = "verification"
            task.description =
                "Checks that every required Weft plugin type is installed and that configured " +
                    "credentials are not empty or placeholders."
            task.sourceFiles.from(scannedSources)
            task.projectRootPath.set(project.projectDir.absolutePath)
            task.installedTypes.set(extension.installedTypes)
            task.pluginTypes.set(extension.pluginTypes)
            task.lookupReceivers.set(extension.lookupReceivers)
            task.allowedCredentialValues.set(extension.allowedCredentialValues)
        }

        project.tasks.matching { it.name == "check" }.configureEach { checkTask ->
            checkTask.dependsOn(verifyPlugins)
        }

        val verifyAgents = project.tasks.register("verifyWeftAgents", WeftAgentsVerifyTask::class.java) { task ->
            task.group = "verification"
            task.description =
                "Checks that this module keeps a hierarchical AGENTS.md landmark that names the module " +
                    "and maps its role, entry points, dependencies, rules, and verification."
            val agentDoc = project.layout.projectDirectory.file(ModuleLandmark.FILE_NAME)
            if (agentDoc.asFile.isFile) {
                task.agentDoc.set(agentDoc)
            }
            task.modulePath.set(project.path)
            task.moduleDirectory.set(moduleDirectory)
            task.moduleNames.set(moduleNames)
            task.required.set(extension.requireModuleAgents)
        }

        project.tasks.matching { it.name == "check" }.configureEach { checkTask ->
            checkTask.dependsOn(verifyAgents)
        }

        val verifyTargets = project.tasks.register("verifyWeftTargets", WeftTargetsVerifyTask::class.java) { task ->
            task.group = "verification"
            task.description =
                "Checks the declared platform targets and their entry points against the module build and AGENTS.md."
            task.targets.set(extension.targets)
            task.appTargets.set(extension.appTargets)
            task.modulePath.set(project.path)
            task.moduleDirectory.set(moduleDirectory)
            if (project.buildFile.isFile) {
                task.buildFile.set(project.buildFile)
            }
            val rootDir = project.rootProject.projectDir
            listOf("build-logic", "buildSrc")
                .map { File(rootDir, it) }
                .filter { it.isDirectory }
                .forEach { directory ->
                    task.conventionSources.from(
                        project.fileTree(directory) { tree -> tree.include("**/*.gradle.kts") },
                    )
                }
            val srcDir = project.layout.projectDirectory.dir("src")
            if (srcDir.asFile.isDirectory) {
                task.sourceRoot.set(srcDir)
            }
            val agentDoc = project.layout.projectDirectory.file(ModuleLandmark.FILE_NAME)
            if (agentDoc.asFile.isFile) {
                task.agentDoc.set(agentDoc)
            }
            task.multiplatform.set(project.provider { project.plugins.hasPlugin("org.jetbrains.kotlin.multiplatform") })
            task.availableCompileTasks.set(project.provider { project.tasks.names.toSet() })
        }

        project.tasks.matching { it.name == "check" }.configureEach { checkTask ->
            checkTask.dependsOn(verifyTargets)
        }

        project.tasks.register("verifyWeftDependencies", WeftDependenciesVerifyTask::class.java) { task ->
            task.group = "verification"
            task.description =
                "Fails when a dependency declared in this module is not on the Weft allowlist, when " +
                    "more than one design system is declared, when Compose UI is declared without one, " +
                    "or when Compose Resources is declared below the Web target's floor."
            task.declaredDependencies.set(project.provider { collectDeclaredDependencies(project) })
            task.declaredDependencyVersions.set(project.provider { collectDeclaredDependencyVersions(project) })
            task.declaredProjectDependencies.set(project.provider { collectProjectDependencies(project) })
            task.designSystemModule.set(extension.designSystemModule)
            task.allowedDependencyGroups.set(extension.allowedDependencyGroups)
            task.allowedDependencies.set(extension.allowedDependencies)
            task.requireDesignSystemForComposeUi.set(extension.requireDesignSystemForComposeUi)
            task.minimumComposeResourcesVersion.set(extension.minimumComposeResourcesVersion)
        }

        project.tasks.register("verifyWeftHealth", WeftHealthCheckTask::class.java) { task ->
            task.group = "verification"
            task.description =
                "Runs every configured and module-declared Weft health check and fails when a " +
                    "credential is blank, rejected, or the endpoint is unreachable."
            task.sourceFiles.from(scannedSources)
            task.projectRootPath.set(project.projectDir.absolutePath)
            task.installedTypes.set(extension.installedTypes)
            task.pluginTypes.set(extension.pluginTypes)
            task.lookupReceivers.set(extension.lookupReceivers)
            task.allowedCredentialValues.set(extension.allowedCredentialValues)
            task.detectCredentialProbes.set(extension.detectHealthChecks)
            task.timeoutSeconds.set(extension.healthCheckTimeoutSeconds)
            task.configuredChecks.set(project.provider { extension.healthCheckSpecs().map { it.toInput() } })
        }

        // The allowlist is opt-in: a build that has not adopted it keeps `check` as it was.
        project.afterEvaluate {
            val verifyDependencies = project.tasks.named("verifyWeftDependencies")
            if (extension.enforceDependencyWhitelist.getOrElse(false)) {
                project.tasks.matching { it.name == "check" }.configureEach { checkTask ->
                    checkTask.dependsOn(verifyDependencies)
                }
            }
            val declaredTargets = extension.targets.getOrElse(emptySet())
            if (declaredTargets.isNotEmpty() && project.plugins.hasPlugin("org.jetbrains.kotlin.multiplatform")) {
                val compileTaskNames = declaredTargets
                    .mapNotNull { WeftTargetSpec.normalize(it) }
                    .distinct()
                    .flatMap { id -> WeftTargetSpec.byId.getValue(id).compileTasks }
                    .filter { taskName -> taskName in project.tasks.names }
                if (compileTaskNames.isNotEmpty()) {
                    verifyTargets.configure { task ->
                        compileTaskNames.forEach { task.dependsOn(it) }
                    }
                }
            }
        }
    }

    /** Module directory relative to the build root, empty for the root project. */
    private fun moduleDirectory(project: Project): String {
        if (project.path == ":") return ""
        val root = project.rootProject.projectDir
        return runCatching { project.projectDir.relativeTo(root).invariantSeparatorsPath }
            .getOrDefault(project.name)
    }

    /** Spellings the module landmark title may use for this module. */
    private fun moduleNames(project: Project, moduleDirectory: String): List<String> =
        listOf(
            project.path,
            project.path.removePrefix(":").replace(':', '/'),
            project.name,
            moduleDirectory,
            project.projectDir.name,
        ).filter { it.isNotBlank() }.distinct()
}
