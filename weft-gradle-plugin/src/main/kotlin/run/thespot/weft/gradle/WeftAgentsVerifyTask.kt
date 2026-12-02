package run.thespot.weft.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import run.thespot.weft.gradle.analysis.ModuleLandmark
import run.thespot.weft.gradle.analysis.WeftReport
import java.io.File

/**
 * Offline check that this module keeps a hierarchical `AGENTS.md` landmark.
 *
 * Each Weft-managed module owns one `AGENTS.md` that names the module and maps what it owns, where
 * its code is entered, what it depends on and what depends on it, the rules that hold inside it,
 * and how to verify it. An agent reads that file instead of the whole repository, so context and
 * tokens go into the work rather than into orientation. The task fails with the module path and
 * the missing part, and it never rewrites the document.
 *
 * Runs inside `check`, so a module cannot be merged without its landmark. A generated or vendored
 * Gradle module that cannot carry one disables the rule explicitly with
 * `weft { requireModuleAgents = false }`.
 */
@DisableCachingByDefault(because = "The landmark check only reports findings and produces no reusable outputs.")
public abstract class WeftAgentsVerifyTask : DefaultTask() {
    /** This module's `AGENTS.md`; absent when the module has none. */
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val agentDoc: RegularFileProperty

    /** Gradle path of the module, for example `:core:network`. */
    @get:Input
    public abstract val modulePath: Property<String>

    /** Module directory relative to the build root, for example `core/network`. */
    @get:Input
    public abstract val moduleDirectory: Property<String>

    /** Spellings the title may use to name this module. */
    @get:Input
    public abstract val moduleNames: ListProperty<String>

    /** Whether the module is required to keep the landmark at all. */
    @get:Input
    public abstract val required: Property<Boolean>

    @TaskAction
    public fun verify() {
        if (!required.getOrElse(true)) {
            logger.lifecycle("Weft module AGENTS.md verification is disabled for ${modulePath.get()}.")
            return
        }

        val document = agentDoc.orNull?.asFile?.takeIf { file -> file.isFile }
        val problems = if (document == null) {
            listOf(
                "${relativeDocPath()} does not exist. Add it with the module title, its role, entry points and " +
                    "public API, dependencies and hierarchy, module rules, and verification commands.",
            )
        } else {
            val text = document.readText()
            ModuleLandmark.evaluate(
                document = text,
                moduleNames = moduleNames.get(),
                parentDocExists = parentDocExists(document, text),
            )
        }

        if (problems.isNotEmpty()) {
            throw GradleException(WeftReport.moduleAgents(modulePath.get(), moduleDirectory.get(), problems))
        }
        logger.lifecycle("Weft module AGENTS.md verified for ${modulePath.get()}: landmark sections are present.")
    }

    /** Whether any relative `AGENTS.md` link in the document resolves next to it. */
    private fun parentDocExists(document: File, text: String): Boolean {
        val directory = document.parentFile ?: return false
        return ModuleLandmark.agentDocLinks(text).any { link ->
            File(directory, link).isFile
        }
    }

    private fun relativeDocPath(): String {
        val directory = moduleDirectory.get().trim('/', '.')
        return if (directory.isEmpty()) {
            ModuleLandmark.FILE_NAME
        } else {
            "$directory/${ModuleLandmark.FILE_NAME}"
        }
    }
}
