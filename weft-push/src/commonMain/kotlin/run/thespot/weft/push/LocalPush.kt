package run.thespot.weft.push

import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftPlugin

/**
 * Local-notification-only push capability.
 *
 * [FirebasePush] is a provider adapter: it registers the installation with Firebase Cloud Messaging
 * and also presents local notifications. [LocalPush] keeps everything that does not need a provider
 * - presenting a notification with [PushPlugin.showNotification], cancelling it, and reading the
 * platform's notification authorization with [PushPlugin.permissionStatus] - and installs it through
 * the same [PushPlugin] type. A screen written against the contract therefore runs unchanged in a
 * build that ships no Firebase configuration.
 *
 * It differs from [FirebasePush] in exactly one place: there is no remote provider, so
 * [PushPlugin.register] reports that rather than pretending to register, and
 * [PushPlugin.registrationId] stays `null`. Install one of the two per app: both provide
 * [PushPlugin], and the registry rejects a second installation of the same type.
 *
 * Android needs an application context for the platform notification service; call
 * `WeftPushAndroid.initialize(context)` from the app's entry point (the same way `initializeWeftGps`
 * works). iOS, Desktop, and Web need no setup: iOS presents through `UNUserNotificationCenter`,
 * Desktop through the host's notification presenter, and Web through the browser `Notification`
 * API. iOS asks for authorization with `LocalPush.requestNotificationPermission()`; Android owns its
 * runtime permission dialog in app code because it needs an Activity result launcher.
 *
 * ```kotlin
 * Weft {
 *     install(LocalPush)
 * }
 * ```
 */
public object LocalPush : WeftPlugin<FirebasePushConfig, PushPlugin> {
    override val type: KClass<PushPlugin> = PushPlugin::class

    override val pluginName: String = "LocalPush"

    override fun prepare(block: FirebasePushConfig.() -> Unit): PushPlugin {
        val config = FirebasePushConfig().apply(block)
        return createLocalPushPlugin(config)
    }

    override fun install(plugin: PushPlugin, scope: Weft) {
        PushEventHub.messageProcessor = plugin.messageProcessor
    }
}

/** The answer a local-only runtime gives when the app asks it to register with a provider. */
internal const val LOCAL_PUSH_REGISTER_MESSAGE: String =
    "LocalPush presents local notifications only and has no push provider to register with. " +
        "Install FirebasePush for remote delivery."

/**
 * A [PushPlugin] with no provider behind it: the shared notification stream, the app's processing
 * policy, and the platform's own presentation and permission APIs, but no registration.
 *
 * The platform actuals ([createLocalPushPlugin]) reuse the same presentation and permission code
 * [FirebasePush] uses, so a notification shown here is identical to one shown by the provider
 * adapter.
 */
internal abstract class LocalPushRuntime(
    override val messageProcessor: PushMessageProcessor,
) : PushPlugin {
    override val registrationId: StateFlow<PushRegistrationId?> = MutableStateFlow(null)

    override val notifications: Flow<PushNotification> = PushEventHub.notifications

    override suspend fun register() {
        throw PushException(LOCAL_PUSH_REGISTER_MESSAGE)
    }

    override suspend fun unregister(): Unit = Unit
}

internal expect fun createLocalPushPlugin(config: FirebasePushConfig): PushPlugin
