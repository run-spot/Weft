package run.thespot.weft.analytics

import platform.Foundation.NSUserDefaults
import swiftPMImport.run.thespot.weft.weft.analytics.FIRAnalytics

/**
 * `FirebaseAnalytics` behind [WeftAnalyticsAdapter] on iOS.
 *
 * The Firebase iOS SDK exposes Analytics as an Objective-C module, so this adapter is a thin
 * translation of the common values into the `NSDictionary` Firebase expects. `screen` sends
 * Firebase's own `screen_view` event; every other event keeps its own name.
 *
 * Nothing is sent until the app has configured `FirebaseApp` (a `GoogleService-Info.plist` in the
 * app bundle, or an explicit `FirebaseApp.configure()`), which is the app's job — the module never
 * configures Firebase for it.
 */
public class IosFirebaseAnalyticsAdapter : WeftAnalyticsAdapter {
    override val name: String = "firebase"

    override fun track(event: WeftAnalyticsEvent) {
        FIRAnalytics.logEventWithName(event.name, event.parameters.toFirebaseParameters())
    }

    override fun screen(screen: WeftAnalyticsScreen) {
        val parameters = buildMap<Any?, Any> {
            put("firebase_screen", screen.name)
            screen.className?.let { put("firebase_screen_class", it) }
            putAll(screen.parameters.toFirebaseParameters())
        }
        FIRAnalytics.logEventWithName(SCREEN_VIEW_EVENT_NAME, parameters)
    }

    override fun identify(identity: WeftAnalyticsIdentity?) {
        FIRAnalytics.setUserID(identity?.userId)
        identity?.traits?.forEach { (key, value) ->
            FIRAnalytics.setUserPropertyString(value.asText(), forName = key)
        }
    }

    override fun setUserProperties(properties: Map<String, WeftAnalyticsValue>) {
        properties.forEach { (key, value) ->
            FIRAnalytics.setUserPropertyString(value.asText(), forName = key)
        }
    }

    override suspend fun flush(): Unit = Unit

    override fun close(): Unit = Unit

    internal companion object {
        const val SCREEN_VIEW_EVENT_NAME: String = "screen_view"
    }
}

internal fun Map<String, WeftAnalyticsValue>.toFirebaseParameters(): Map<Any?, Any> =
    buildMap {
        forEach { (key, value) ->
            when (value) {
                is WeftAnalyticsValue.Text -> put(key, value.value)
                is WeftAnalyticsValue.Integer -> put(key, value.value)
                is WeftAnalyticsValue.Decimal -> put(key, value.value)
                is WeftAnalyticsValue.Flag -> put(key, value.value)
            }
        }
    }

/** The iOS sentinel store: one boolean in the app's standard user defaults. */
internal class IosWeftCrashSentinelStore(private val key: String) : WeftCrashSentinelStore {
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults

    override fun wasSessionOpen(): Boolean = defaults.boolForKey(key)

    override fun openSession() {
        defaults.setBool(true, forKey = key)
    }

    override fun closeSession() {
        defaults.setBool(false, forKey = key)
    }
}

public actual fun createWeftCrashSentinelStore(name: String): WeftCrashSentinelStore =
    IosWeftCrashSentinelStore(name)
