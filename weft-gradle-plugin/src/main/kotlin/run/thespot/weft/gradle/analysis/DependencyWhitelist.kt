package run.thespot.weft.gradle.analysis

/**
 * Direct-dependency allowlist used by `verifyWeftDependencies`.
 *
 * The policy is the one in `harness/dependency-policy.json`: an app ships its features from a small
 * set of Weft and platform libraries, and a new third-party library is a policy change rather than a
 * one-off build edit. The check looks only at dependencies the build declares directly; anything
 * approved may still bring its own transitive dependencies.
 */
internal object DependencyWhitelist {
    /**
     * Groups a Weft app may depend on without further configuration.
     *
     * An entry matches its own group and any dotted child, so `org.jetbrains.compose` covers
     * `org.jetbrains.compose.runtime`, and a `.*` entry such as `androidx.*` covers the whole
     * AndroidX family. Callers restrict or extend this list with `weft { allowedDependencyGroups }`.
     */
    val defaultGroups: List<String> = listOf(
        "run.thespot.weft",
        "run.thespot.montage",
        // Approved so a :weft-designsystem:* leaf passes the allowlist; the forbidden-UI rule
        // keeps an app or feature module from declaring the same library.
        "top.yukonga.miuix",
        "de.jensklingenberg.ktorfit",
        "org.jetbrains.kotlin",
        "org.jetbrains.compose",
        "org.jetbrains.androidx.lifecycle",
        "org.jetbrains.androidx.navigation3",
        "org.jetbrains.androidx.navigationevent",
        "org.jetbrains.kotlinx",
        "io.ktor",
        "io.insert-koin",
        "androidx.*",
        "com.google.*",
    )

    val forbiddenUiGroups: List<String> = listOf(
        "androidx.compose.material", "androidx.compose.material3",
        "org.jetbrains.compose.material", "org.jetbrains.compose.material3",
        // The design systems own their underlying library. An app or feature module must use the
        // Weft contract instead of depending on Montage or MIUIX directly.
        "run.thespot.montage", "top.yukonga.miuix",
    )

    /** Published design-system artifacts an app may declare, at most one of them. */
    val designSystemArtifacts: List<String> = listOf(
        "run.thespot.weft:weft-designsystem-montage",
        "run.thespot.weft:weft-designsystem-material3",
        "run.thespot.weft:weft-designsystem-miuix",
    )

    /** Gradle project paths of the design-system leaves, for a multi-project Weft build. */
    val designSystemProjectPaths: List<String> = listOf(
        ":weft-designsystem:montage",
        ":weft-designsystem:material3",
        ":weft-designsystem:miuix",
    )

    fun isForbiddenUi(usage: Usage): Boolean = forbiddenUiGroups.any { matchesGroup(it, usage.group) }

    fun isComposeUi(usage: Usage): Boolean = composeUiGroups.any { matchesGroup(it, usage.group) }

    private val composeUiGroups = listOf(
        "org.jetbrains.compose.ui", "org.jetbrains.compose.foundation", "org.jetbrains.compose.material",
        "org.jetbrains.compose.material3", "org.jetbrains.compose.components",
        "androidx.compose.ui", "androidx.compose.foundation", "androidx.compose.material",
        "androidx.compose.material3",
    )

    /** A declared external module dependency, kept as `configuration` plus `group:name`. */
    data class Usage(
        val configuration: String,
        val group: String,
        val name: String,
    ) {
        val coordinate: String get() = "$group:$name"
    }

    fun isApproved(
        usage: Usage,
        allowedDependencies: Set<String>,
        allowedGroups: Set<String>,
    ): Boolean {
        if (usage.coordinate in allowedDependencies) return true
        return allowedGroups.any { matchesGroup(it, usage.group) }
    }

    /** True when [pattern] approves [group] exactly, as a dotted child, or through a wildcard. */
    fun matchesGroup(pattern: String, group: String): Boolean {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return false
        return when {
            trimmed == "*" -> true
            trimmed.endsWith(".*") -> {
                val prefix = trimmed.removeSuffix(".*")
                group == prefix || group.startsWith("$prefix.")
            }

            trimmed.endsWith("*") -> group.startsWith(trimmed.removeSuffix("*"))
            else -> group == trimmed || group.startsWith("$trimmed.")
        }
    }

    fun uiReport(violations: List<Usage>): String = buildString {
        appendLine("Weft UI verification failed: ${violations.size} declared dependenc${if (violations.size == 1) "y uses" else "ies use"} a design-system library directly.")
        violations.forEach { appendLine("- `${it.coordinate}` is declared in `${it.configuration}`.") }
        appendLine()
        appendLine(
            "App and feature modules must not declare `run.thespot.montage:montage-kmp`, " +
                "`androidx.compose.material*`, `org.jetbrains.compose.material*`, or " +
                "`top.yukonga.miuix.kmp:*` directly. Use the `Weft*` components and `WeftTheme` " +
                "tokens from `:weft-core`; only the `:weft-designsystem:*` leaves may depend on an " +
                "underlying library.",
        )
        append(
            "If a component is missing from the installed design system, do not work around it in " +
                "the app; add it to Weft through a policy change. For a true exception, explicitly " +
                "approve only that coordinate with `weft { allowedDependencies.add(\"group:name\") }`.",
        )
    }

    /** The message a failing single-design-system check shows. */
    fun designSystemSelectionReport(declared: List<String>): String = buildString {
        appendLine(
            "Weft design-system verification failed: ${declared.size} design systems are declared " +
                "in this module, but an app must install exactly one.",
        )
        declared.forEach { appendLine("- `$it` is declared.") }
        appendLine()
        appendLine(
            "Keep exactly one of `:weft-designsystem:montage` (default), " +
                "`:weft-designsystem:material3`, or `:weft-designsystem:miuix`, and remove the others.",
        )
        append(
            "The runtime also rejects a second installation with `DuplicateWeftPluginException`, " +
                "because every design system installs under `WeftDesignSystem`.",
        )
    }

    /** The message shown when Compose UI is declared without a design system. */
    fun designSystemRequiredReport(ui: List<Usage>): String = buildString {
        appendLine("Weft UI verification failed: Compose UI dependencies require one Weft design system.")
        ui.forEach { appendLine("- `${it.coordinate}` is declared in `${it.configuration}`.") }
        appendLine()
        appendLine(
            "Add exactly one of `:weft-designsystem:montage` (default), " +
                "`:weft-designsystem:material3`, or `:weft-designsystem:miuix` to this module.",
        )
        append(
            "Screen code uses the `Weft*` components from `:weft-core`; a module that only exposes " +
                "Compose foundations without app UI sets `weft { requireDesignSystemForComposeUi = false }`.",
        )
    }

    /** The message a failing `verifyWeftDependencies` run shows. Contains no credential material. */
    fun report(violations: List<Usage>): String = buildString {
        appendLine(
            "Weft dependency verification failed: ${violations.size} declared " +
                "dependenc${if (violations.size == 1) "y is" else "ies are"} not on the allowlist.",
        )
        violations.forEach { usage ->
            appendLine()
            appendLine("- `${usage.coordinate}` is declared in `${usage.configuration}`.")
        }
        appendLine()
        appendLine(
            "Approve a group in `weft { allowedDependencyGroups.add(\"<group>\") }`, approve the " +
                "exact module in `weft { allowedDependencies.add(\"<group>:<name>\") }`, or remove " +
                "the dependency.",
        )
        appendLine()
        append(
            "Set `weft { enforceDependencyWhitelist = true }` to run this check with `check`; a " +
                "release job can also run `./gradlew verifyWeftDependencies` directly.",
        )
    }
}
