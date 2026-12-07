package run.thespot.weft.billing

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext

/**
 * Process-wide wiring an Android app gives the billing module.
 *
 * Google Play Billing needs an application context for its connection and a foreground Activity for
 * the purchase sheet. An app calls [initializeWeftBilling] once at startup and
 * [attachWeftBillingActivity] while a screen that can buy is in front:
 *
 * ```kotlin
 * class MainActivity : ComponentActivity() {
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         initializeWeftBilling(applicationContext)
 *         super.onCreate(savedInstanceState)
 *     }
 *
 *     override fun onStart() { super.onStart(); attachWeftBillingActivity(this) }
 *     override fun onStop() { detachWeftBillingActivity(this); super.onStop() }
 * }
 * ```
 *
 * Holding the Activity weakly keeps a rotation or a finish from pinning the old window: a purchase
 * after [detachWeftBillingActivity] reports [PurchaseFailureReason.NotConfigured] rather than using
 * a destroyed Activity.
 */
public object WeftBillingAndroid {
    private var applicationContext: Context? = null
    private var activityReference: WeakReference<Activity>? = null

    /** Stores [context]'s application context for the Play Billing connection. */
    public fun initialize(context: Context) {
        applicationContext = context.applicationContext
    }

    /** Makes [activity] the foreground Activity a purchase sheet may use. */
    public fun attachActivity(activity: Activity) {
        activityReference = WeakReference(activity)
    }

    /** Forgets [activity] when it leaves the foreground; a newer Activity stays attached. */
    public fun detachActivity(activity: Activity) {
        if (activityReference?.get() === activity) activityReference = null
    }

    internal fun contextOrNull(): Context? = applicationContext

    internal fun activityOrNull(): Activity? = activityReference?.get()
}

/** Stores the application context. Call once before [createPurchaseManager] on Android. */
public fun initializeWeftBilling(context: Context): Unit = WeftBillingAndroid.initialize(context)

/** Attaches the foreground Activity a purchase sheet may use. */
public fun attachWeftBillingActivity(activity: Activity): Unit =
    WeftBillingAndroid.attachActivity(activity)

/** Detaches the foreground Activity without clearing the store connection. */
public fun detachWeftBillingActivity(activity: Activity): Unit =
    WeftBillingAndroid.detachActivity(activity)

/**
 * The Android bridge for a hosted checkout, when an app prefers a browser payment to Play Billing
 * (for example a market where Play Billing is unavailable, or a web-only product).
 *
 * It starts an `ACTION_VIEW` intent in the device browser. The app's deep-link handler converts the
 * return URL with [parseCheckoutCallback] and calls [deliverCallback].
 */
public class AndroidExternalCheckoutBridge(
    private val contextProvider: () -> Context? = { WeftBillingAndroid.contextOrNull() },
) : ExternalCheckoutBridge {
    private val mutableCallbacks = MutableSharedFlow<ExternalCheckoutCallback>(extraBufferCapacity = 16)

    override val callbacks: Flow<ExternalCheckoutCallback> = mutableCallbacks.asSharedFlow()

    override suspend fun open(url: String): Boolean = withContext(Dispatchers.Main) {
        val context = contextProvider() ?: return@withContext false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    override fun deliverCallback(callback: ExternalCheckoutCallback) {
        mutableCallbacks.tryEmit(callback)
    }
}

/** The Android checkout bridge; a hosted checkout opens in the device browser. */
public actual fun defaultExternalCheckoutBridge(): ExternalCheckoutBridge =
    AndroidExternalCheckoutBridge()

/**
 * The Android store strategy: Play Billing when the app initialized a context, a hosted checkout
 * when one is configured, then the mock catalog when the build allows it.
 */
public actual fun createPurchaseManager(config: BillingConfig): PurchaseManager {
    val context = WeftBillingAndroid.contextOrNull()
    val store: PurchaseStore = when {
        context != null -> GooglePlayPurchaseStore(
            context = context,
            activityProvider = { WeftBillingAndroid.activityOrNull() },
            typeHints = config.catalog.associate { it.id to it.type },
        )
        config.webCheckoutProvider != null -> WebCheckoutPurchaseStore(
            catalog = config.catalog,
            provider = config.webCheckoutProvider,
            appAccountToken = config.appAccountToken,
        )
        config.allowMockFallback -> MockPurchaseStore(config.catalog)
        else -> UnsupportedPurchaseStore(
            detail = "Call initializeWeftBilling(context) before creating the manager.",
        )
    }
    return DefaultPurchaseManager(store, config.appAccountToken)
}
