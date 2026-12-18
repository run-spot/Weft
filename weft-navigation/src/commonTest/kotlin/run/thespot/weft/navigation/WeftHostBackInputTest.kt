package run.thespot.weft.navigation

import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import kotlin.test.Test
import kotlin.test.assertEquals

class WeftHostBackInputTest {
    @Test
    fun buttonAndGestureUseTheSameHandler() {
        val events = mutableListOf<String>()
        val dispatcher = NavigationEventDispatcher()
        dispatcher.addHandler(object : NavigationEventHandler<NavigationEventInfo>(
            initialInfo = NavigationEventInfo.None,
            isBackEnabled = true,
        ) {
            override fun onBackStarted(event: NavigationEvent) { events += "start" }
            override fun onBackProgressed(event: NavigationEvent) { events += "progress ${event.progress}" }
            override fun onBackCancelled() { events += "cancel" }
            override fun onBackCompleted() { events += "complete" }
        })
        val input = WeftHostBackInput()
        dispatcher.addInput(input)
        input.complete()
        input.progress(NavigationEvent())
        input.start(NavigationEvent())
        input.start(NavigationEvent())
        input.progress(NavigationEvent(progress = 0.5f))
        input.cancel()
        input.cancel()
        input.start(NavigationEvent())
        input.complete()
        assertEquals(listOf("complete", "start", "progress 0.5", "cancel", "start", "complete"), events)
        dispatcher.removeInput(input)
    }
}
