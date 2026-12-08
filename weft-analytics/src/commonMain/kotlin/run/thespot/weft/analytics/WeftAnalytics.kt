package run.thespot.weft.analytics

import kotlin.reflect.KClass
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftPlugin

/**
 * The analytics capability, installed as a [WeftPlugin].
 *
 * ```kotlin
 * Weft {
 *     install(WeftAnalytics) {
 *         adapters = listOf(FirebaseAnalyticsAdapter(context))
 *         consent = WeftAnalyticsConsent.Unknown
 *     }
 * }
 * ```
 *
 * The plugin is resolved by its capability type, `weft.get<AnalyticsPlugin>()`, so a feature module
 * never names the provider. Installing no adapter is legal: [prepare] then returns [NoOpAnalytics]
 * and screens keep working.
 */
public object WeftAnalytics : WeftPlugin<WeftAnalyticsConfig, AnalyticsPlugin> {
    override val type: KClass<AnalyticsPlugin> = AnalyticsPlugin::class

    override val pluginName: String = "WeftAnalytics"

    override fun prepare(block: WeftAnalyticsConfig.() -> Unit): AnalyticsPlugin {
        val config = WeftAnalyticsConfig().apply(block)
        config.validate()
        return createAnalyticsPlugin(config)
    }

    override fun install(plugin: AnalyticsPlugin, scope: Weft) {
        // The registry already exposes the prepared plugin under [AnalyticsPlugin]; nothing global
        // has to be published the way a push or location hub does.
    }
}

/** Builds the plugin an installation produces; a configuration with no adapter is a no-op. */
internal fun createAnalyticsPlugin(config: WeftAnalyticsConfig): AnalyticsPlugin {
    if (config.adapters.isEmpty()) return NoOpAnalytics
    return CompositeAnalytics(
        adapters = config.adapters,
        crashAdapters = config.crashAdapters,
        rules = config.rules(),
        initialConsent = config.consent,
        bufferLimit = config.bufferLimit,
        dispatch = config.dispatch,
    )
}
