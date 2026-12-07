package run.thespot.weft.share

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/** The dispatcher a handler uses on Android when the app does not supply a scope. */
internal actual fun weftDeepLinkDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Main

/**
 * The Android share sheet.
 *
 * The chooser is launched as an activity result so the sheet's lifetime is the composition's, and the
 * chosen target comes back through the `EXTRA_CHOSEN_COMPONENT_INTENT_SENDER` callback the platform
 * sends when the user picks a target. Android reports only that a target was chosen, never that the
 * target sent anything, so the result is [WeftShareResult.HandedOff] and the documentation says so.
 *
 * Shared files go into `cacheDir/weft-share/` and leave through the module's own `FileProvider`
 * (`${applicationId}.weft.share`), which the manifest contributes; a target receives a read grant for
 * exactly those URIs.
 */
@Composable
internal actual fun rememberWeftPlatformShareSheet(
    session: WeftShareSession,
    onResult: (WeftShareResult) -> Unit,
): WeftShareLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnResult by rememberUpdatedState(onResult)
    val launcher = remember(session, context, scope) {
        AndroidWeftShareLauncher(context = context, session = session, scope = scope) { result ->
            latestOnResult(result)
        }
    }
    val chooser = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        launcher.onChooserClosed(result.resultCode == Activity.RESULT_OK)
    }
    SideEffect { launcher.bind(chooser) }
    DisposableEffect(launcher) {
        launcher.attachReceiver()
        onDispose { launcher.detachReceiver() }
    }
    return launcher
}

/** Owns the chooser contract, the chosen-component relay, and the cache files of one request. */
private class AndroidWeftShareLauncher(
    private val context: Context,
    private val session: WeftShareSession,
    private val scope: CoroutineScope,
    private val onResult: (WeftShareResult) -> Unit,
) : WeftShareLauncher {
    override val capability: WeftShareCapability = WeftShareCapability.Sheet

    override val state: StateFlow<WeftShareState> get() = session.state

    private var chooser: ActivityResultLauncher<Intent>? = null
    private var token: Int = -1
    private var chosenTarget: String? = null
    private var receiver: BroadcastReceiver? = null

    /** Stores the contract the composition registered; it lives as long as the launcher. */
    fun bind(chooser: ActivityResultLauncher<Intent>) {
        this.chooser = chooser
    }

    /** Registers the relay that receives the chosen component. */
    fun attachReceiver() {
        if (receiver != null) return
        val relay = object : BroadcastReceiver() {
            override fun onReceive(relayContext: Context?, intent: Intent?) {
                val component = intent?.let { chosenComponentOf(it) } ?: return
                chosenTarget = component
            }
        }
        receiver = relay
        try {
            ContextCompat.registerReceiver(
                context,
                relay,
                IntentFilter(CHOSEN_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } catch (exception: Exception) {
            // A platform that refuses the relay still gets the activity result, so the share reports
            // HandedOff without a target instead of failing.
            receiver = null
        }
    }

    /** Unregisters the relay; a composition that ends mid-request leaves no receiver behind. */
    fun detachReceiver() {
        val relay = receiver ?: return
        receiver = null
        try {
            context.unregisterReceiver(relay)
        } catch (exception: IllegalArgumentException) {
            // Already unregistered by the platform.
        }
    }

    override fun share(request: WeftShareRequest) {
        val requestToken = session.begin()
        token = requestToken
        chosenTarget = null
        request.emptyContentFailure()?.let {
            session.finish(requestToken, WeftShareResult.Failed(it), onResult)
            return
        }
        if (request.content.totalSizeBytes() > WEFT_SHARE_ANDROID_MAX_BYTES) {
            session.finish(
                requestToken,
                WeftShareResult.Failed(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.FileTooLarge,
                        message = "the share carries ${request.content.totalSizeBytes()} bytes, " +
                            "more than the ${WEFT_SHARE_ANDROID_MAX_BYTES} byte chooser limit",
                    ),
                ),
                onResult,
            )
            return
        }
        val contract = chooser
        if (contract == null) {
            session.finish(requestToken, notConfigured(), onResult)
            return
        }
        val target = try {
            buildTargetIntent(request, requestToken)
        } catch (exception: Exception) {
            session.finish(
                requestToken,
                WeftShareResult.Failed(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.Platform,
                        message = exception.message ?: "the share intent could not be built",
                        cause = exception,
                    ),
                ),
                onResult,
            )
            return
        }
        val chooserIntent = Intent.createChooser(target, request.chooserTitle)
        chooserCallbackSender()?.let { sender ->
            chooserIntent.putExtra(Intent.EXTRA_CHOSEN_COMPONENT_INTENT_SENDER, sender)
        }
        try {
            contract.launch(chooserIntent)
        } catch (exception: Exception) {
            session.finish(
                requestToken,
                WeftShareResult.Failed(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.Platform,
                        message = exception.message ?: "the chooser could not be presented",
                        cause = exception,
                    ),
                ),
                onResult,
            )
        }
    }

    /** Receives the chooser's activity result and settles the request. */
    fun onChooserClosed(succeeded: Boolean) {
        val requestToken = token
        if (requestToken < 0) return
        token = -1
        // The chosen-component broadcast can arrive just after the activity result, so give it a
        // moment before deciding that the user dismissed the sheet.
        scope.launch {
            if (chosenTarget == null && succeeded) delay(CHOSEN_GRACE_MILLIS)
            val target = chosenTarget
            chosenTarget = null
            val result = if (target != null) {
                WeftShareResult.HandedOff(target)
            } else {
                WeftShareResult.Cancelled
            }
            session.finish(requestToken, result, onResult)
        }
    }

    private fun buildTargetIntent(request: WeftShareRequest, requestToken: Int): Intent {
        val content = request.content
        val intent = when (content) {
            is WeftShareContent.Text -> sendIntent(SEND_TEXT).apply {
                putExtra(Intent.EXTRA_TEXT, content.text)
            }
            is WeftShareContent.Link -> sendIntent(SEND_TEXT).apply {
                putExtra(Intent.EXTRA_TEXT, linkText(content))
            }
            is WeftShareContent.File -> {
                val uri = writeShareFile(content.file, requestToken)
                sendIntent(content.file.mimeType).apply {
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = clipDataOf(uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            is WeftShareContent.Files -> {
                val uris = content.files.mapIndexed { index, file ->
                    writeShareFile(file, requestToken + index)
                }
                sendIntent(content.files.first().mimeType).apply {
                    action = SEND_MULTIPLE
                    type = commonMimeType(content.files)
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                    clipData = clipDataOf(uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
        request.subject?.let { intent.putExtra(Intent.EXTRA_SUBJECT, it) }
        request.previewTitle?.let { intent.putExtra(Intent.EXTRA_TITLE, it) }
        // Android can exclude a component, not a class of target, so `excludedTargets` is ignored
        // here; the module's documentation states that instead of pretending to honour it.
        return intent
    }

    private fun sendIntent(type: String): Intent = Intent(SEND).apply { this.type = type }

    private fun linkText(link: WeftShareContent.Link): String =
        link.text?.let { "${it}\n${link.url}" } ?: link.url

    private fun commonMimeType(files: List<WeftShareFile>): String {
        val first = files.first().mimeType
        return if (files.all { it.mimeType == first }) first else "*/*"
    }

    private fun clipDataOf(uris: List<Uri>): ClipData? {
        val first = uris.firstOrNull() ?: return null
        val clip = ClipData.newRawUri("weft-share", first)
        for (index in 1 until uris.size) {
            clip.addItem(ClipData.Item(uris[index]))
        }
        return clip
    }

    private fun clipDataOf(uri: Uri): ClipData = ClipData.newRawUri("weft-share", uri)

    private fun writeShareFile(file: WeftShareFile, index: Int): Uri {
        val directory = File(context.cacheDir, CACHE_DIRECTORY)
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("the share cache directory could not be created")
        }
        val target = File(directory, safeName(file.name, index))
        target.writeBytes(file.bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}$AUTHORITY_SUFFIX", target)
    }

    private fun safeName(name: String, index: Int): String {
        val trimmed = name.substringAfterLast('/').ifBlank { "shared-$index" }
        return if (trimmed.length <= MAX_NAME_LENGTH) trimmed else trimmed.takeLast(MAX_NAME_LENGTH)
    }

    /**
     * The `IntentSender` the chooser answers with when the user picks a target.
     *
     * `Intent.createChooser` fills the sender with a `ComponentName`, and a mutable pending intent is
     * required for the platform to write that extra in. A platform that refuses to build one leaves
     * the chooser working and the result without a target.
     */
    private fun chooserCallbackSender(): IntentSender? = try {
        val callback = Intent(CHOSEN_ACTION).setPackage(context.packageName)
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            callback,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        pending.intentSender
    } catch (exception: Exception) {
        null
    }

    private fun notConfigured(): WeftShareResult = WeftShareResult.Unavailable(
        WeftShareFailure(
            reason = WeftShareFailureReason.NotConfigured,
            message = "The share sheet was launched before its activity result contract was " +
                "registered; host the screen in a ComponentActivity.",
        ),
    )

    private fun chosenComponentOf(intent: Intent): String? {
        val component: ComponentName? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT, ComponentName::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT)
        }
        return component?.let { "${it.packageName}/${it.className}" }
    }

    private companion object {
        const val SEND = "android.intent.action.SEND"
        const val SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE"
        const val SEND_TEXT = "text/plain"
        const val CACHE_DIRECTORY = "weft-share"
        const val AUTHORITY_SUFFIX = ".weft.share"
        const val CHOSEN_ACTION = "run.thespot.weft.share.CHOSEN"
        const val CHOSEN_GRACE_MILLIS = 300L
        const val MAX_NAME_LENGTH = 96
    }
}
