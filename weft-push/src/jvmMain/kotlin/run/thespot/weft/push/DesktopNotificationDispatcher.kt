package run.thespot.weft.push

import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Presents and withdraws OS notifications on Desktop.
 *
 * The interface exists so the runtime is testable without a GUI session and so a host that cannot
 * present notifications answers honestly instead of claiming success. Each implementation reports
 * [PushPermissionStatus.GRANTED] only after its OS presenter answered a probe, and
 * [PushPermissionStatus.UNAVAILABLE] otherwise.
 */
internal interface DesktopNotificationDispatcher {
    suspend fun availability(): PushPermissionStatus

    suspend fun show(request: PushNotificationRequest)

    suspend fun cancel(id: String)

    suspend fun cancelAll()
}

/** Chooses the presenter for [os]; an unknown OS presents nothing. */
internal fun desktopNotificationDispatcher(
    os: DesktopOs = DesktopOs.fromOsName(System.getProperty("os.name").orEmpty()),
    runner: DesktopCommandRunner = SystemDesktopCommandRunner,
    environment: Map<String, String> = System.getenv(),
    applicationName: String = "Weft",
): DesktopNotificationDispatcher = when (os) {
    DesktopOs.MACOS -> MacOsNotificationDispatcher(runner, applicationName)
    DesktopOs.WINDOWS -> WindowsNotificationDispatcher(runner, applicationName)
    DesktopOs.LINUX -> LinuxNotificationDispatcher(runner, environment, applicationName)
    DesktopOs.UNKNOWN -> UnavailableDesktopNotificationDispatcher
}

/** Headless or unsupported host: nothing is shown and availability is [PushPermissionStatus.UNAVAILABLE]. */
internal object UnavailableDesktopNotificationDispatcher : DesktopNotificationDispatcher {
    override suspend fun availability(): PushPermissionStatus = PushPermissionStatus.UNAVAILABLE

    override suspend fun show(request: PushNotificationRequest): Unit = Unit

    override suspend fun cancel(id: String): Unit = Unit

    override suspend fun cancelAll(): Unit = Unit
}

/**
 * macOS notifications through `osascript display notification`.
 *
 * macOS owns notification authorization: the system can mute an app even though the command
 * succeeds, and AppleScript exposes no query for that state, so this presenter reports
 * [PushPermissionStatus.GRANTED] once `osascript` answers and documents the gap instead of
 * pretending to know. A delivered banner cannot be dismissed through AppleScript, so `cancel`
 * and `cancelAll` are no-ops on this platform.
 */
internal class MacOsNotificationDispatcher(
    private val runner: DesktopCommandRunner,
    private val applicationName: String,
) : DesktopNotificationDispatcher {
    private var available: Boolean? = null

    override suspend fun availability(): PushPermissionStatus {
        val cached = available ?: runner.run(listOf("osascript", "-e", "return \"weft\"")).let { result ->
            (result.succeeded && result.output.contains("weft")).also { available = it }
        }
        return if (cached) PushPermissionStatus.GRANTED else PushPermissionStatus.UNAVAILABLE
    }

    override suspend fun show(request: PushNotificationRequest) {
        if (availability() != PushPermissionStatus.GRANTED) return
        val title = request.title?.takeIf { it.isNotBlank() } ?: applicationName
        val script = buildString {
            append("display notification \"")
            append(appleScriptEscape(request.body.orEmpty()))
            append("\" with title \"")
            append(appleScriptEscape(title))
            append('"')
            request.groupKey?.takeIf { it.isNotBlank() }?.let { group ->
                append(" subtitle \"")
                append(appleScriptEscape(group))
                append('"')
            }
            if (request.soundEnabled) append(" sound name \"default\"")
        }
        runner.run(listOf("osascript", "-e", script))
    }

    override suspend fun cancel(id: String): Unit = Unit

    override suspend fun cancelAll(): Unit = Unit
}

/**
 * Windows toast notifications through an encoded PowerShell command.
 *
 * The script is passed with `-EncodedCommand` (UTF-16LE Base64) so notification text never needs
 * shell quoting. Windows attributes a toast to the given application id and offers no API to
 * dismiss it from a script, so `cancel` and `cancelAll` are no-ops on this platform.
 */
internal class WindowsNotificationDispatcher(
    private val runner: DesktopCommandRunner,
    private val applicationName: String,
) : DesktopNotificationDispatcher {
    private var available: Boolean? = null

    override suspend fun availability(): PushPermissionStatus {
        val cached = available ?: runner.run(listOf("powershell", "-NoProfile", "-NonInteractive", "-Command", "exit 0"))
            .let { result -> result.succeeded.also { available = it } }
        return if (cached) PushPermissionStatus.GRANTED else PushPermissionStatus.UNAVAILABLE
    }

    override suspend fun show(request: PushNotificationRequest) {
        if (availability() != PushPermissionStatus.GRANTED) return
        val script = windowsToastScript(request, applicationName)
        runner.run(
            listOf("powershell", "-NoProfile", "-NonInteractive", "-EncodedCommand", encodePowerShellCommand(script)),
        )
    }

    override suspend fun cancel(id: String): Unit = Unit

    override suspend fun cancelAll(): Unit = Unit
}

/**
 * Linux desktop notifications through `notify-send`.
 *
 * The presenter requires a graphical session (`DISPLAY`, `WAYLAND_DISPLAY`, or a session bus), so a
 * headless server reports [PushPermissionStatus.UNAVAILABLE] and shows nothing. `notify-send
 * --print-id` returns the notification server's id, which this presenter keeps so `cancel` can call
 * `org.freedesktop.Notifications.CloseNotification` through `gdbus`. When `gdbus` is absent the
 * notification stays on screen; the runtime documents that limit instead of failing.
 */
internal class LinuxNotificationDispatcher(
    private val runner: DesktopCommandRunner,
    private val environment: Map<String, String> = System.getenv(),
    private val applicationName: String = "Weft",
) : DesktopNotificationDispatcher {
    private var available: Boolean? = null
    private val presentedIds = ConcurrentHashMap<String, String>()

    private fun hasGraphicalSession(): Boolean =
        environment["DISPLAY"]?.isNotBlank() == true ||
            environment["WAYLAND_DISPLAY"]?.isNotBlank() == true ||
            environment["DBUS_SESSION_BUS_ADDRESS"]?.isNotBlank() == true

    override suspend fun availability(): PushPermissionStatus {
        if (!hasGraphicalSession()) return PushPermissionStatus.UNAVAILABLE
        val cached = available ?: runner.run(listOf("notify-send", "--help")).let { result ->
            result.succeeded.also { available = it }
        }
        return if (cached) PushPermissionStatus.GRANTED else PushPermissionStatus.UNAVAILABLE
    }

    override suspend fun show(request: PushNotificationRequest) {
        if (availability() != PushPermissionStatus.GRANTED) return
        val command = buildList {
            add("notify-send")
            add("--app-name")
            add(applicationName)
            add("--print-id")
            request.groupKey?.takeIf { it.isNotBlank() }?.let { group ->
                add("--hint=string:x-canonical-private-synchronous:$group")
            }
            if (!request.soundEnabled) add("--hint=boolean:suppress-sound:true")
            add("--")
            add(request.title?.takeIf { it.isNotBlank() } ?: applicationName)
            add(request.body.orEmpty())
        }
        val result = runner.run(command)
        val nativeId = result.output.lineSequence().map(String::trim).firstOrNull { it.isNotEmpty() }.orEmpty()
        if (result.succeeded && nativeId.isNotEmpty()) {
            presentedIds[request.id] = nativeId
        }
    }

    override suspend fun cancel(id: String) {
        val nativeId = presentedIds.remove(id) ?: return
        if (nativeId.isBlank()) return
        runner.run(closeNotificationCommand(nativeId))
    }

    override suspend fun cancelAll() {
        val ids = presentedIds.values.toList()
        presentedIds.clear()
        ids.filter(String::isNotBlank).forEach { nativeId -> runner.run(closeNotificationCommand(nativeId)) }
    }
}

/** Escapes a value for an AppleScript string literal. */
internal fun appleScriptEscape(value: String): String = buildString(value.length) {
    value.forEach { char ->
        when (char) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> Unit
            '\t' -> append("\\t")
            else -> append(char)
        }
    }
}

/** Escapes a value for XML text or attribute content in a toast document. */
internal fun xmlEscape(value: String): String = buildString(value.length) {
    value.forEach { char ->
        when (char) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> append(char)
        }
    }
}

/** Builds the PowerShell script that shows one toast notification. */
internal fun windowsToastScript(request: PushNotificationRequest, applicationName: String): String {
    val title = request.title?.takeIf { it.isNotBlank() } ?: applicationName
    val body = request.body.orEmpty()
    val audio = if (request.soundEnabled) "" else "<audio silent=\"true\"/>"
    val xml = "<toast><visual><binding template=\"ToastGeneric\"><text>${xmlEscape(title)}</text>" +
        "<text>${xmlEscape(body)}</text></binding></visual>$audio</toast>"
    val escapedApplicationId = xmlEscape(applicationName).replace("'", "''")
    return buildString {
        appendLine("\$ErrorActionPreference = 'Stop'")
        appendLine("[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null")
        appendLine("[Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom, ContentType = WindowsRuntime] | Out-Null")
        appendLine("\$xml = New-Object Windows.Data.Xml.Dom.XmlDocument")
        appendLine("\$xml.LoadXml('${xml.replace("'", "''")}')")
        appendLine("\$toast = New-Object Windows.UI.Notifications.ToastNotification \$xml")
        append("[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('$escapedApplicationId').Show(\$toast)")
    }
}

/** Encodes a PowerShell script for `-EncodedCommand`, which expects UTF-16LE Base64. */
internal fun encodePowerShellCommand(script: String): String =
    Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))

/** Builds the D-Bus call that closes one freedesktop notification. */
internal fun closeNotificationCommand(nativeId: String): List<String> = listOf(
    "gdbus",
    "call",
    "--session",
    "--dest",
    "org.freedesktop.Notifications",
    "--object-path",
    "/org/freedesktop/Notifications",
    "--method",
    "org.freedesktop.Notifications.CloseNotification",
    nativeId,
)
