package run.thespot.weft.analytics

import java.io.File

/**
 * The Desktop analytics surface.
 *
 * No desktop platform carries an analytics SDK, and this module does not ship one, so the Desktop
 * adapter is a [NoSinkAnalyticsAdapter]: it accepts calls, counts them, and lets the plugin report
 * [WeftAnalyticsStatus.Off] with [WeftAnalyticsOffReason.Unavailable]. An app that wants desktop
 * telemetry installs its own [WeftAnalyticsAdapter] (a server-side collector, for example).
 */
public fun DesktopAnalyticsAdapter(): WeftAnalyticsAdapter =
    NoSinkAnalyticsAdapter(name = "desktop")

/**
 * The JVM sentinel store: one file in the system temporary directory.
 *
 * A sentinel marker is a hint, not a durable record, so a temp file survives a relaunch on the same
 * machine and disappears with the machine.
 */
internal class DesktopWeftCrashSentinelStore(private val file: File) : WeftCrashSentinelStore {
    override fun wasSessionOpen(): Boolean = file.isFile

    override fun openSession() {
        file.parentFile?.mkdirs()
        file.writeText("open")
    }

    override fun closeSession() {
        file.delete()
    }
}

public actual fun createWeftCrashSentinelStore(name: String): WeftCrashSentinelStore {
    val directory = File(System.getProperty("java.io.tmpdir"), "weft-analytics")
    return DesktopWeftCrashSentinelStore(File(directory, "$name.session"))
}
