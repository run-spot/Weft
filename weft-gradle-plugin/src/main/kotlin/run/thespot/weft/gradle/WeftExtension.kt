package run.thespot.weft.gradle

import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import run.thespot.weft.gradle.analysis.ComposeResourcesVersion
import run.thespot.weft.gradle.analysis.DependencyWhitelist
import javax.inject.Inject

/**
 * Configuration for the Weft verification tasks.
 *
 * ```kotlin
 * plugins {
 *     id("run.thespot.weft.verify")
 * }
 *
 * weft {
 *     // Module code is scanned from src/ by default; add a generated or shared source tree here.
 *     sourceDirectories.from("build/generated/weft")
 *
 *     // Plugins published by a dependency, which source scanning cannot see.
 *     installedTypes.add("PushPlugin")
 *     pluginTypes.put("NaverMap", "MapPlugin")
 *
 *     // Apply the direct-dependency allowlist in `check` as well.
 *     enforceDependencyWhitelist = true
 *     allowedDependencyGroups.add("com.example")
 *
 *     // Reject a Compose Resources declaration older than the Web floor (default: the version the
 *     // design-system leaves declare).
 *     minimumComposeResourcesVersion = "1.12"
 *
 *     // Declare the platform targets this module ships (`android`, `ios`, `desktop`, `wasm`;
 *     // aliases `jvm`, `web`). Set `appTargets = true` on product entry-point shells.
 *     targets.set(setOf("android", "ios", "desktop", "wasm"))
 *     appTargets = false
 *
 *     // Endpoints the plugin modules report; the task runs them all in one pass.
 *     healthCheck("supabase") {
 *         url = "https://project.supabase.co/auth/v1/health"
 *         header("apikey", providers.environmentVariable("SUPABASE_ANON_KEY").orNull.orEmpty())
 *     }
 * }
 * ```
 */
public abstract class WeftExtension @Inject constructor(project: Project) {
    private val objects: ObjectFactory = project.objects
    private val healthChecks: MutableList<HealthCheckSpec> = mutableListOf()

    /** Source roots scanned by both tasks. Defaults to the project's `src` directory. */
    public val sourceDirectories: ConfigurableFileCollection = objects.fileCollection()

    /** Glob patterns of files to scan. */
    public val sourceIncludes: SetProperty<String> =
        objects.setProperty(String::class.java).convention(listOf("**/*.kt"))

    /** Glob patterns to skip: build output, generated code, and test source sets by default. */
    public val sourceExcludes: SetProperty<String> = objects.setProperty(String::class.java).convention(
        listOf("**/build/**", "**/generated/**", "**/*Test/**", "**/test/**", "**/androidTest/**"),
    )

    /** Plugin types installed by dependencies, which source scanning cannot resolve. */
    public val installedTypes: SetProperty<String> = objects.setProperty(String::class.java).convention(emptyList())

    /** Plugin symbol to plugin type, for plugin objects declared outside the scanned sources. */
    public val pluginTypes: MapProperty<String, String> =
        objects.mapProperty(String::class.java, String::class.java)

    /** Expressions whose `.get<T>()` counts as a Weft lookup; other `.get<T>()` calls are ignored. */
    public val lookupReceivers: SetProperty<String> =
        objects.setProperty(String::class.java).convention(listOf("weft", "LocalWeft.current"))

    /** Literal values accepted even though they look like placeholders, such as a demo key. */
    public val allowedCredentialValues: SetProperty<String> =
        objects.setProperty(String::class.java).convention(emptyList())

    /** Whether `verifyWeftHealth` also derives probes from credentials written in `install(...)`. */
    public val detectHealthChecks: Property<Boolean> =
        objects.property(Boolean::class.java).convention(true)

    /**
     * Whether `check` also runs `verifyWeftDependencies`.
     *
     * Off by default so an existing build keeps its current dependency set; turning it on is the
     * deliberate step that applies the Weft allowlist to this module.
     */
    public val enforceDependencyWhitelist: Property<Boolean> =
        objects.property(Boolean::class.java).convention(false)

    /**
     * Dependency groups `verifyWeftDependencies` approves.
     *
     * An entry approves its own group and any dotted child (`io.ktor` covers
     * `io.ktor.client.core`), and an entry ending in `.*` approves the whole family
     * (`androidx.*`). The defaults are the standard Weft/KMP/Compose/AndroidX/Google groups; add to
     * them for one more library family, or `set(listOf(...))` to replace them.
     */
    public val allowedDependencyGroups: SetProperty<String> =
        objects.setProperty(String::class.java).convention(DependencyWhitelist.defaultGroups)

    /** Exact `group:name` modules `verifyWeftDependencies` approves beyond the allowed groups. */
    public val allowedDependencies: SetProperty<String> =
        objects.setProperty(String::class.java).convention(listOf("io.coil-kt.coil3:coil-core"))

    /**
     * Requires one Weft design system when this module directly declares Compose UI-layer artifacts.
     * Disable only for a library that exposes Compose UI without app-level design tokens.
     */
    public val requireDesignSystemForComposeUi: Property<Boolean> =
        objects.property(Boolean::class.java).convention(true)

    /**
     * Lowest Compose Resources version `verifyWeftDependencies` accepts for this module.
     *
     * The default is the version the Weft design-system leaves declare. A lower declaration makes
     * Gradle resolve the Compose Resources reader built against Compose 1.10, which dereferences
     * `wasmExports` — an identifier the Kotlin 2.5.0 Web glue no longer defines — so a Web page that
     * renders any Weft screen stays blank. Set the version higher to adopt a newer reader, or set an
     * empty string in a module that is never built for the Web to skip the rule.
     */
    public val minimumComposeResourcesVersion: Property<String> =
        objects.property(String::class.java).convention(ComposeResourcesVersion.MINIMUM)

    /**
     * Marks this module as a `:weft-designsystem:*` leaf.
     *
     * A leaf is the only place an underlying UI library (Montage, Compose Material, or MIUIX) may be
     * declared or imported. The plugin sets this automatically for the `:weft-designsystem:` path; a
     * copied build sets it explicitly.
     */
    public val designSystemModule: Property<Boolean> =
        objects.property(Boolean::class.java).convention(false)

    /**
     * Whether this module must keep a hierarchical `AGENTS.md` landmark.
     *
     * `verifyWeftAgents` runs inside `check` and fails when the module document is missing, does
     * not name the module, is a placeholder, or lacks a landmark section. Each module keeps its own
     * map so an agent reads that file instead of the whole repository, which keeps its context and
     * tokens on the work. Disable only for a generated or vendored Gradle module that cannot carry
     * an agent document of its own.
     */
    public val requireModuleAgents: Property<Boolean> =
        objects.property(Boolean::class.java).convention(true)

    /** Timeout applied to each health check request. */
    public val healthCheckTimeoutSeconds: Property<Int> =
        objects.property(Int::class.java).convention(15)

    /**
     * Platforms this module ships; empty means the module does not declare targets.
     *
     * Allowed ids: `android`, `ios`, `desktop`, `wasm` (aliases: `jvm` for `desktop`, `web` for `wasm`).
     */
    public val targets: SetProperty<String> = objects.setProperty(String::class.java).convention(emptyList())

    /**
     * Marks this module as a product entry point shell for its declared targets.
     *
     * When enabled, `verifyWeftTargets` also verifies the shell entry points (`AndroidManifest.xml`
     * and `setContent` for Android, `mainClass` and `fun main(` for Desktop JVM, `index.html` and
     * `ComposeViewport` for Web Wasm).
     */
    public val appTargets: Property<Boolean> = objects.property(Boolean::class.java).convention(false)

    init {
        sourceDirectories.from(project.layout.projectDirectory.dir("src"))
    }

    /**
     * Adds a health check that `verifyWeftHealth` runs with every other check.
     *
     * A capability library reports its own probes through `WeftPlugin.healthCheck`; this DSL covers
     * an endpoint the build knows about even when the module's probe cannot be read statically, such
     * as a token injected from the environment.
     */
    public fun healthCheck(name: String, configure: Action<HealthCheckSpec>): HealthCheckSpec {
        val spec = HealthCheckSpec(name)
        configure.execute(spec)
        healthChecks += spec
        return spec
    }

    internal fun healthCheckSpecs(): List<HealthCheckSpec> = healthChecks.toList()
}

/** One endpoint added through `weft { healthCheck("name") { ... } }`. */
public class HealthCheckSpec internal constructor(
    /** Name shown in the health report. */
    public val name: String,
) {
    /** Absolute HTTP(S) URL of the endpoint, typically the provider's health route. */
    public var url: String? = null

    /** HTTP method, `GET` unless the endpoint answers another verb. */
    public var method: String = "GET"

    private val headers: MutableMap<String, String> = linkedMapOf()

    /** Adds a request header, usually the credential being verified. */
    public fun header(name: String, value: String) {
        headers[name] = value
    }

    /** Adds several request headers at once. */
    public fun headers(values: Map<String, String>) {
        headers.putAll(values)
    }

    internal fun toInput(): HealthCheckInput = HealthCheckInput(
        name = name,
        url = url.orEmpty(),
        headers = headers.toMap(),
        method = method,
    )
}

/** Immutable health check handed to the task as an input. */
public class HealthCheckInput(
    public val name: String,
    public val url: String,
    public val headers: Map<String, String>,
    public val method: String,
) : java.io.Serializable
