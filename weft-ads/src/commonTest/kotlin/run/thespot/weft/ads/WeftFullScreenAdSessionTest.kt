package run.thespot.weft.ads

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class WeftFullScreenAdSessionTest {
    private val events = mutableListOf<WeftAdEvent>()

    private fun session(): WeftFullScreenAdSession =
        WeftFullScreenAdSession(adUnitId = "ca-app-pub-1/2") { events += it }

    @Test
    fun walksTheLoadShowDismissCycle() {
        val session = session()
        assertEquals(WeftAdPhase.Idle, session.state.value.phase)

        session.markLoading()
        assertEquals(WeftAdPhase.Loading, session.state.value.phase)

        session.markReady()
        assertTrue(session.state.value.isReady)

        session.markShowing()
        assertEquals(WeftAdPhase.Showing, session.state.value.phase)

        session.markDismissed()
        assertEquals(WeftAdPhase.Dismissed, session.state.value.phase)
        assertEquals(
            listOf(
                WeftAdEvent.Loaded("ca-app-pub-1/2"),
                WeftAdEvent.Opened("ca-app-pub-1/2"),
                WeftAdEvent.Closed("ca-app-pub-1/2"),
            ),
            events,
        )
    }

    @Test
    fun showingWithoutALoadedAdFailsInsteadOfOpening() {
        val session = session()
        session.markShowing()
        val failure = session.state.value.failure
        assertIs<WeftAdFailure>(failure)
        assertEquals(WeftAdFailureReason.NotConfigured, failure.reason)
        assertEquals(WeftAdPhase.Failed, session.state.value.phase)
    }

    @Test
    fun aRewardIsEmittedOnceAndKeptOnTheState() = runTest {
        val session = session()
        val received = mutableListOf<WeftAdReward>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            session.rewards.collect { received += it }
        }

        session.markReady()
        val reward = WeftAdReward(type = "coins", amount = 5.0)
        session.markReward(reward)

        collector.cancel()
        assertEquals(listOf(reward), received)
        assertEquals(reward, session.state.value.lastReward)
        assertIs<WeftAdEvent.Rewarded>(events.last())
    }

    @Test
    fun aFailedLoadKeepsTheFailure() {
        val session = session()
        session.markLoading()
        session.markFailed(WeftAdFailure(WeftAdFailureReason.NoFill, "No fill"))
        assertEquals(WeftAdPhase.Failed, session.state.value.phase)
        assertEquals(WeftAdFailureReason.NoFill, session.state.value.failure?.reason)
    }

    @Test
    fun rewardRejectsInvalidAmounts() {
        assertIs<IllegalArgumentException>(
            runCatching { WeftAdReward(type = "coins", amount = -1.0) }.exceptionOrNull(),
        )
        assertIs<IllegalArgumentException>(
            runCatching { WeftAdReward(type = "", amount = 1.0) }.exceptionOrNull(),
        )
    }

    @Test
    fun aNewSessionKeepsNoReward() {
        assertNull(session().state.value.lastReward)
    }
}
