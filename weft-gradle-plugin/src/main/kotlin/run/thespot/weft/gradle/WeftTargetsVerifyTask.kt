package run.thespot.weft.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import run.thespot.weft.gradle.analysis.WeftReport
import java.io.File

/**
 * Offline check that verifies a module's declared platform targets, conventions, source sets,
 * entry points, `AGENTS.md` coverage, and target-scoped HTTP engine placement.
 *
 * Wired into `check` and skipped with a lifecycle log when `weft { targets }` is empty.
 */
@DisableCachingByDefault(because = "The offline target check only reports findings and produces no reusable outputs.")
public abstract class WeftTargetsVerifyTask : DefaultTask() {
    /** Declared target ids (`android`, `ios`, `desktop`, `wasm`; aliases `jvm`, `web`). */
    @get:Input
    public abstract val targets: SetProperty<String>

    /** Whether this module is a product entry-point shell for its declared targets. */
    @get:Input
    public abstract val appTargets: Property<Boolean>

    /** Gradle path of the module, for example `:composeApp`. */
    @get:Input
    public abstract val modulePath: Property<String>

    /** Module directory relative to the build root, for example `composeApp`. */
    @get:Input
    public abstract val moduleDirectory: Property<String>

    /** Module build script (`build.gradle.kts` or `build.gradle`). */
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val buildFile: RegularFileProperty

    /** Convention scripts under root `build-logic` or `buildSrc`. */
    @get:InputFiles
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val conventionSources: ConfigurableFileCollection

    /** Module source root directory (`src`). */
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val sourceRoot: DirectoryProperty

    /** Module `AGENTS.md` landmark document. */
    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val agentDoc: RegularFileProperty

    /** Whether the Kotlin Multiplatform plugin is applied to this module. */
    @get:Input
    public abstract val multiplatform: Property<Boolean>

    /** Task names registered on this module, used to verify KMP target compile tasks. */
    @get:Input
    public abstract val availableCompileTasks: SetProperty<String>

    @TaskAction
    public fun verify() {
        val rawTargets = targets.getOrElse(emptySet())
        if (rawTargets.isEmpty()) {
            logger.lifecycle("No Weft targets declared for ${modulePath.get()}; skipping target verification.")
            return
        }

        val problems = mutableListOf<String>()
        val normalized = linkedSetOf<String>()
        for (raw in rawTargets) {
            val canonical = WeftTargetSpec.normalize(raw)
            if (canonical == null) {
                problems += "unknown target `$raw` in `${modulePath.get()}`; choose from " +
                    "${WeftTargetSpec.orderedIds.joinToString(", ")} (aliases: jvm, web)."
                continue
            }
            if (!normalized.add(canonical)) {
                problems += "duplicate target `$canonical` (via `$raw`) in `${modulePath.get()}`; declare each target once."
            }
        }
        val canonicalTargets = WeftTargetSpec.orderedIds.filter { it in normalized }

        val buildScriptFile = buildFile.orNull?.asFile?.takeIf { it.isFile }
        val buildText = buildScriptFile?.readText().orEmpty()
        val conventionText = conventionSources.files
            .filter { it.isFile }
            .joinToString("\n") { it.readText() }
        val combinedTargetText = "$buildText\n$conventionText"
        val isAppShell = appTargets.getOrElse(false)
        val isMultiplatform = multiplatform.getOrElse(false)
        val srcRoot = sourceRoot.orNull?.asFile
        val tasks = availableCompileTasks.getOrElse(emptySet())

        // 4. Module applies a weft.* convention plugin.
        if (!WEFT_CONVENTION_RE.containsMatchIn(buildText)) {
            problems += "`${modulePath.get()}` must apply a `weft.*` convention plugin " +
                "(`id(\"weft.<name>\")` or `alias(libs.plugins.weft...)`) in `build.gradle.kts`."
        }

        for (targetId in canonicalTargets) {
            val spec = WeftTargetSpec.byId.getValue(targetId)

            // 2. Target declaration via convention or gradleTarget marker.
            val conventionRegex = Regex("""\bid\s*\(\s*["']${Regex.escape(spec.convention)}["']\s*\)""")
            val hasStandardTarget =
                conventionRegex.containsMatchIn(combinedTargetText) || spec.gradleTarget in combinedTargetText
            val hasAppTarget = isAppShell && spec.appMarkers.any { marker -> marker in combinedTargetText }
            if (!hasStandardTarget && !hasAppTarget) {
                problems += "`${modulePath.get()}` declares target `${spec.id}` (${spec.title}) but its build " +
                    "or conventions do not apply `id(\"${spec.convention}\")` or declare `${spec.gradleTarget}`."
            }

            // 3. Platform source set directory exists.
            val acceptedSourceSets = if (isAppShell && spec.id == "android") {
                listOf("main", spec.sourceSet)
            } else {
                listOf(spec.sourceSet)
            }
            val sourceSetExists = srcRoot != null && acceptedSourceSets.any { File(srcRoot, it).isDirectory }
            if (!sourceSetExists) {
                val expected = acceptedSourceSets.first()
                problems += "`${modulePath.get()}` declares target `${spec.id}` (${spec.title}) but " +
                    "`src/$expected` does not exist; create `src/$expected` or remove the target."
            }

            // 5. Multiplatform modules must expose at least one compile task for the target.
            if (isMultiplatform && spec.compileTasks.none { it in tasks }) {
                problems += "`${modulePath.get()}` is multiplatform and declares target `${spec.id}` (${spec.title}), " +
                    "but none of its compile tasks (${spec.compileTasks.joinToString(", ")}) are registered."
            }

            // 6. Product entry-point shell checks for non-iOS targets.
            if (isAppShell) {
                verifyAppEntrypoints(spec, srcRoot, buildText, problems)
            }
        }

        // 7. AGENTS.md exists and mentions every declared target.
        val docFile = agentDoc.orNull?.asFile?.takeIf { it.isFile }
        if (docFile == null) {
            problems += "`${modulePath.get()}` is missing `AGENTS.md`; add it and document the declared " +
                "targets (${canonicalTargets.joinToString(", ")})."
        } else {
            val docText = docFile.readText().lowercase()
            for (targetId in canonicalTargets) {
                val spec = WeftTargetSpec.byId.getValue(targetId)
                val mentionsTitle = spec.title.lowercase() in docText
                val mentionsId = Regex("""\b${Regex.escape(spec.id)}\b""").containsMatchIn(docText)
                if (!mentionsTitle && !mentionsId) {
                    problems += "`${modulePath.get()}` AGENTS.md must mention declared target " +
                        "`${spec.id}` (${spec.title})."
                }
            }
        }

        // 8. Target-specific HTTP engine coordinates must not appear inside a commonMain dependency block.
        if (buildText.isNotEmpty()) {
            val buildLabel = buildScriptFile?.name ?: "build.gradle.kts"
            problems += findCommonMainEngineViolations(buildText, buildLabel)
        }

        if (problems.isNotEmpty()) {
            throw GradleException(WeftReport.targets(modulePath.get(), moduleDirectory.get(), problems))
        }

        logger.lifecycle("Weft targets verified for ${modulePath.get()}: ${canonicalTargets.joinToString(", ")}.")
    }

    private fun verifyAppEntrypoints(
        spec: WeftTargetSpec,
        srcRoot: File?,
        buildText: String,
        problems: MutableList<String>,
    ) {
        when (spec.id) {
            "android" -> {
                val manifest = srcRoot?.let { File(it, "main/AndroidManifest.xml") }
                if (manifest == null || !manifest.isFile) {
                    problems += "`${modulePath.get()}` Android app shell is missing `src/main/AndroidManifest.xml`."
                }
                val mainDir = srcRoot?.let { File(it, "main") }
                if (!containsKotlinMarker(mainDir, "setContent")) {
                    problems += "`${modulePath.get()}` Android app shell requires a Kotlin file under `src/main` " +
                        "calling `setContent`."
                }
            }

            "desktop" -> {
                if ("mainClass" !in buildText) {
                    problems += "`${modulePath.get()}` Desktop JVM app shell must configure `mainClass` in `build.gradle.kts`."
                }
                val jvmDir = srcRoot?.let { File(it, "jvmMain") }
                if (!containsKotlinMarker(jvmDir, "fun main(")) {
                    problems += "`${modulePath.get()}` Desktop JVM app shell requires a Kotlin file under `src/jvmMain` " +
                        "declaring `fun main(`."
                }
            }

            "wasm" -> {
                val indexHtml = srcRoot?.let { File(it, "wasmJsMain/resources/index.html") }
                if (indexHtml == null || !indexHtml.isFile) {
                    problems += "`${modulePath.get()}` Web Wasm app shell is missing `src/wasmJsMain/resources/index.html`."
                }
                val wasmDir = srcRoot?.let { File(it, "wasmJsMain") }
                if (!containsKotlinMarker(wasmDir, "ComposeViewport")) {
                    problems += "`${modulePath.get()}` Web Wasm app shell requires a Kotlin file under `src/wasmJsMain` " +
                        "calling `ComposeViewport`."
                }
            }

            // iOS entry points are checked by weft.py because iosApp is an Xcode project, not a Gradle module.
            else -> Unit
        }
    }

    private fun containsKotlinMarker(directory: File?, marker: String): Boolean {
        if (directory == null || !directory.isDirectory) return false
        return directory.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .any { marker in it.readText() }
    }

    private fun findCommonMainEngineViolations(buildText: String, buildLabel: String): List<String> {
        val clean = stripCommentsPreservingLines(buildText)
        val commonMainLines = mutableSetOf<Int>()

        // Match `commonMain.dependencies { ... }`, `commonMain { ... }`, `val commonMain by getting { ... }`,
        // and `named("commonMain") { ... }` blocks.
        for (match in COMMON_MAIN_BLOCK_RE.findAll(clean)) {
            val openBrace = match.range.last
            val closeBrace = findMatchingBrace(clean, openBrace) ?: continue
            val startLine = lineNumberAt(clean, openBrace)
            val endLine = lineNumberAt(clean, closeBrace)
            for (line in startLine..endLine) {
                commonMainLines += line
            }
        }

        // Match direct `commonMainImplementation(...)` / `commonMainApi(...)` / etc. declarations.
        val lines = clean.lines()
        lines.forEachIndexed { index, line ->
            if (COMMON_MAIN_CONFIG_RE.containsMatchIn(line)) {
                commonMainLines += index + 1
            }
        }

        val violations = mutableListOf<String>()
        for (lineNumber in commonMainLines.sorted()) {
            val line = lines.getOrNull(lineNumber - 1).orEmpty()
            for (engine in PLATFORM_ENGINES) {
                if (engine.artifact in line || engine.catalogAlias in line) {
                    violations += "$buildLabel:$lineNumber declares target-specific HTTP engine " +
                        "`io.ktor:${engine.artifact}` inside `commonMain`; move it to `${engine.sourceSet}`."
                }
            }
        }
        return violations
    }

    private fun stripCommentsPreservingLines(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        while (i < source.length) {
            when {
                source.startsWith("//", i) -> {
                    while (i < source.length && source[i] != '\n') {
                        out.append(' ')
                        i++
                    }
                }

                source.startsWith("/*", i) -> {
                    var depth = 0
                    while (i < source.length) {
                        if (source.startsWith("/*", i)) {
                            depth++
                            out.append("  ")
                            i += 2
                        } else if (source.startsWith("*/", i)) {
                            depth--
                            out.append("  ")
                            i += 2
                            if (depth == 0) break
                        } else {
                            out.append(if (source[i] == '\n') '\n' else ' ')
                            i++
                        }
                    }
                }

                else -> {
                    out.append(source[i])
                    i++
                }
            }
        }
        return out.toString()
    }

    private fun findMatchingBrace(source: String, openIndex: Int): Int? {
        var depth = 0
        for (i in openIndex until source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun lineNumberAt(source: String, offset: Int): Int {
        var line = 1
        for (i in 0 until offset.coerceAtMost(source.length)) {
            if (source[i] == '\n') line++
        }
        return line
    }

    private data class PlatformEngine(
        val artifact: String,
        val catalogAlias: String,
        val sourceSet: String,
    )

    private companion object {
        val WEFT_CONVENTION_RE = Regex("""\bid\s*\(\s*["']weft\.|\balias\s*\(\s*libs\.plugins\.weft\b""")
        val COMMON_MAIN_BLOCK_RE = Regex(
            """(?:\bcommonMain(?:\s*\.\s*dependencies|\s+by\s+getting)?|\bnamed\s*\(\s*["']commonMain["']\s*\))\s*\{""",
        )
        val COMMON_MAIN_CONFIG_RE = Regex("""\bcommonMain(?:Implementation|Api|CompileOnly|RuntimeOnly)\s*\(""")
        val PLATFORM_ENGINES = listOf(
            PlatformEngine("ktor-client-okhttp", "ktor.client.okhttp", "androidMain"),
            PlatformEngine("ktor-client-darwin", "ktor.client.darwin", "iosMain"),
            PlatformEngine("ktor-client-cio", "ktor.client.cio", "jvmMain"),
            PlatformEngine("ktor-client-js", "ktor.client.js", "wasmJsMain"),
        )
    }
}

internal data class WeftTargetSpec(
    val id: String,
    val title: String,
    val sourceSet: String,
    val convention: String,
    val gradleTarget: String,
    val compileTasks: List<String>,
    val appMarkers: List<String>,
) {
    companion object {
        val orderedIds: List<String> = listOf("android", "ios", "desktop", "wasm")

        val aliases: Map<String, String> = mapOf(
            "jvm" to "desktop",
            "web" to "wasm",
        )

        val byId: Map<String, WeftTargetSpec> = listOf(
            WeftTargetSpec(
                id = "android",
                title = "Android",
                sourceSet = "androidMain",
                convention = "weft.target-android",
                gradleTarget = "androidTarget(",
                compileTasks = listOf("compileDebugKotlinAndroid", "compileKotlinAndroid"),
                appMarkers = listOf("weft.android-app", "com.android.application"),
            ),
            WeftTargetSpec(
                id = "ios",
                title = "iOS",
                sourceSet = "iosMain",
                convention = "weft.target-ios",
                gradleTarget = "iosArm64(",
                compileTasks = listOf("compileKotlinIosArm64"),
                appMarkers = emptyList(),
            ),
            WeftTargetSpec(
                id = "desktop",
                title = "Desktop JVM",
                sourceSet = "jvmMain",
                convention = "weft.target-desktop",
                gradleTarget = "jvm(",
                compileTasks = listOf("compileKotlinJvm"),
                appMarkers = listOf("weft.jvm-app"),
            ),
            WeftTargetSpec(
                id = "wasm",
                title = "Web Wasm",
                sourceSet = "wasmJsMain",
                convention = "weft.target-wasm",
                gradleTarget = "wasmJs(",
                compileTasks = listOf("compileKotlinWasmJs"),
                appMarkers = listOf("weft.wasm-app"),
            ),
        ).associateBy { it.id }

        fun normalize(raw: String): String? {
            val trimmed = raw.trim().lowercase()
            val mapped = aliases[trimmed] ?: trimmed
            return if (mapped in byId) mapped else null
        }
    }
}
