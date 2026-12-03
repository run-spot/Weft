package run.thespot.weft.webview.desktop

import com.sun.jna.Pointer
import org.junit.Assume.assumeTrue
import org.junit.Test
import run.thespot.weft.webview.desktop.objc.Objc
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

/**
 * The macOS bridge without a window: the Objective-C runtime work every `WKWebView` delegate needs.
 *
 * A CI runner has no window server, so this test skips itself off macOS and creates no `NSView`.
 * What it does verify on macOS is exactly the risky part of the bridge — string marshalling, a class
 * created in the runtime, and a Java implementation invoked by the Objective-C runtime.
 */
class MacOsBridgeTest {
    @Test
    fun stringsRoundTripThroughFoundation() {
        assumeMac()
        val string = Objc.str("weft-webview")
        assertEquals("weft-webview", Objc.string(string))
        assertEquals(null, Objc.string(null))
    }

    @Test
    fun aClassCreatedAtRuntimeCallsBackIntoTheJvm() {
        assumeMac()
        val calls = AtomicInteger()
        val implementation = Hit { self, command, argument ->
            assertEquals("payload", Objc.string(argument))
            calls.incrementAndGet()
        }
        val clazz = Objc.createClass(
            "WeftWebViewBridgeTestReceiver",
            listOf(Objc.ObjcMethod(selector = "weftHandle:", types = "v@:@", implementation = implementation)),
        )
        val instance = clazz.instantiate()
        val argument = Objc.str("payload")
        Objc.send(instance, "performSelector:withObject:", Objc.sel("weftHandle:"), argument)
        assertEquals(1, calls.get())
    }

    @Test
    fun theRuntimeReportsAMissingClassWithoutCrashing() {
        assumeMac()
        assertEquals(null, Objc.cls("WeftWebViewClassThatCannotExist"))
    }

    private fun assumeMac() {
        assumeTrue(
            "the Objective-C bridge only exists on macOS",
            System.getProperty("os.name").orEmpty().lowercase().let { it.contains("mac") || it.contains("darwin") },
        )
    }

    private fun interface Hit : com.sun.jna.Callback {
        fun invoke(self: Pointer?, command: Pointer?, argument: Pointer?)
    }
}
