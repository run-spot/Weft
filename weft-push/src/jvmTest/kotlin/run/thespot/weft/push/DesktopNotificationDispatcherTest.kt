package run.thespot.weft.push

import kotlinx.coroutines.runBlocking
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopNotificationDispatcherTest {
    private val request = PushNotificationRequest(
        id = "order-42",
        title = "Order \"42\" <ready>",
        body = "Line one\nLine two",
        groupKey = "orders",
        soundEnabled = true,
    )

    // region macOS

    @Test
    fun macOsPresentsThroughAppleScriptWithEscapedText() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(0, "weft") }
        val dispatcher = MacOsNotificationDispatcher(runner, "Weft Test")

        assertEquals(PushPermissionStatus.GRANTED, dispatcher.availability())
        dispatcher.show(request)

        val command = runner.commandsStartingWith("osascript").last()
        assertEquals("osascript", command[0])
        assertEquals("-e", command[1])
        val script = command[2]
        assertTrue(script.startsWith("display notification \"Line one\\nLine two\" with title \"Order \\\"42\\\" <ready>\""))
        assertContains(script, " subtitle \"orders\"")
        assertContains(script, "sound name \"default\"")
    }

    @Test
    fun macOsFallsBackToTheApplicationNameAndStaysSilentWhenAsked() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(0, "weft") }
        val dispatcher = MacOsNotificationDispatcher(runner, "Weft Test")

        dispatcher.show(PushNotificationRequest(id = "x", body = "Only body", soundEnabled = false))

        val script = runner.commandsStartingWith("osascript").last()[2]
        assertContains(script, "with title \"Weft Test\"")
        assertFalse(script.contains("sound name"))
    }

    @Test
    fun macOsReportsUnavailableWhenTheProbeFailsAndSkipsPresentation() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(127, "osascript: not found") }
        val dispatcher = MacOsNotificationDispatcher(runner, "Weft Test")

        assertEquals(PushPermissionStatus.UNAVAILABLE, dispatcher.availability())
        dispatcher.show(request)
        assertEquals(1, runner.commands.size, "only the availability probe should run")

        dispatcher.cancel("order-42")
        dispatcher.cancelAll()
        assertEquals(1, runner.commands.size, "macOS cannot dismiss a delivered notification")
    }

    // endregion

    // region Windows

    @Test
    fun windowsPresentsAnEncodedToastScript() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(0, "") }
        val dispatcher = WindowsNotificationDispatcher(runner, "Weft Test")

        assertEquals(PushPermissionStatus.GRANTED, dispatcher.availability())
        dispatcher.show(request)

        val command = runner.commandsStartingWith("powershell").last()
        assertEquals("-EncodedCommand", command[3])
        val script = String(Base64.getDecoder().decode(command[4]), Charsets.UTF_16LE)
        assertContains(script, "ToastNotificationManager")
        assertContains(script, "Order &quot;42&quot; &lt;ready&gt;")
        assertContains(script, "Line one\nLine two")
        assertContains(script, "CreateToastNotifier('Weft Test')")
        assertFalse(script.contains("<audio silent"))
    }

    @Test
    fun windowsAddsSilentAudioWhenSoundIsDisabled() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(0, "") }
        val dispatcher = WindowsNotificationDispatcher(runner, "Weft Test")

        dispatcher.show(PushNotificationRequest(id = "quiet", title = "Quiet", soundEnabled = false))

        val script = String(
            Base64.getDecoder().decode(runner.commandsStartingWith("powershell").last()[4]),
            Charsets.UTF_16LE,
        )
        assertContains(script, "<audio silent=\"true\"/>")
    }

    @Test
    fun windowsReportsUnavailableWhenPowerShellIsMissing() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(127, "powershell: not found") }
        val dispatcher = WindowsNotificationDispatcher(runner, "Weft Test")

        assertEquals(PushPermissionStatus.UNAVAILABLE, dispatcher.availability())
        dispatcher.show(request)
        assertEquals(1, runner.commands.size)
    }

    // endregion

    // region Linux

    @Test
    fun linuxPresentsWithNotifySendAndClosesTheReturnedId() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(0, "42\n") }
        val dispatcher = LinuxNotificationDispatcher(runner, mapOf("DISPLAY" to ":0"), "Weft Test")

        assertEquals(PushPermissionStatus.GRANTED, dispatcher.availability())
        dispatcher.show(request)

        val show = runner.commandsStartingWith("notify-send").last()
        assertContains(show, "--app-name")
        assertContains(show, "--print-id")
        assertContains(show, "--hint=string:x-canonical-private-synchronous:orders")
        assertEquals("--", show[show.size - 3])
        assertEquals("Order \"42\" <ready>", show[show.size - 2])
        assertEquals("Line one\nLine two", show[show.size - 1])

        dispatcher.cancel("order-42")
        val close = runner.commandsStartingWith("gdbus").last()
        assertEquals("42", close.last())
        assertEquals("org.freedesktop.Notifications.CloseNotification", close[close.size - 2])

        dispatcher.cancel("order-42")
        assertEquals(1, runner.commandsStartingWith("gdbus").size, "an unknown id must not run a command")
    }

    @Test
    fun linuxReportsUnavailableWithoutAGraphicalSession() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(0, "42") }
        val dispatcher = LinuxNotificationDispatcher(runner, emptyMap(), "Weft Test")

        assertEquals(PushPermissionStatus.UNAVAILABLE, dispatcher.availability())
        dispatcher.show(request)
        assertTrue(runner.commands.isEmpty(), "a headless session must not probe or present")
    }

    @Test
    fun linuxReportsUnavailableWhenNotifySendIsMissing() = runBlocking {
        val runner = RecordingDesktopCommandRunner { DesktopCommandResult(127, "notify-send: not found") }
        val dispatcher = LinuxNotificationDispatcher(runner, mapOf("WAYLAND_DISPLAY" to "wayland-0"), "Weft Test")

        assertEquals(PushPermissionStatus.UNAVAILABLE, dispatcher.availability())
        dispatcher.show(request)
        assertEquals(1, runner.commands.size)
    }

    @Test
    fun linuxCancelAllClosesEveryPresentedNotification() = runBlocking {
        val ids = ArrayDeque(listOf("7", "8"))
        val runner = RecordingDesktopCommandRunner { command ->
            if (command.first() == "notify-send" && command.contains("--print-id")) {
                DesktopCommandResult(0, ids.removeFirst())
            } else {
                DesktopCommandResult(0, "")
            }
        }
        val dispatcher = LinuxNotificationDispatcher(runner, mapOf("DBUS_SESSION_BUS_ADDRESS" to "unix:path=/tmp/bus"), "Weft Test")

        dispatcher.show(PushNotificationRequest(id = "a", title = "A"))
        dispatcher.show(PushNotificationRequest(id = "b", title = "B"))
        dispatcher.cancelAll()

        val closed = runner.commandsStartingWith("gdbus").map { it.last() }
        assertEquals(listOf("7", "8"), closed)
    }

    // endregion

    @Test
    fun unknownPlatformsPresentNothing() = runBlocking {
        val dispatcher = desktopNotificationDispatcher(os = DesktopOs.UNKNOWN)
        assertEquals(PushPermissionStatus.UNAVAILABLE, dispatcher.availability())
        dispatcher.show(request)
        dispatcher.cancelAll()
    }

    @Test
    fun osNamesMapToTheExpectedPresenters() {
        assertEquals(DesktopOs.MACOS, DesktopOs.fromOsName("Mac OS X"))
        assertEquals(DesktopOs.WINDOWS, DesktopOs.fromOsName("Windows 11"))
        assertEquals(DesktopOs.LINUX, DesktopOs.fromOsName("Linux"))
        assertEquals(DesktopOs.UNKNOWN, DesktopOs.fromOsName("SunOS"))
    }

    @Test
    fun appleScriptEscapingKeepsTheScriptSingleLine() {
        assertEquals("a\\\"b\\\\c\\nd", appleScriptEscape("a\"b\\c\nd"))
        assertEquals("&lt;tag&gt; &amp; &quot;q&quot;", xmlEscape("<tag> & \"q\""))
    }
}
