package run.thespot.weft.media

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame

class WeftMediaSessionTest {
    private fun image(id: String = "content://photo/1"): WeftPickedImage = WeftPickedImage(
        id = id,
        source = WeftMediaSource.Picker,
        mimeType = WeftImageFormat.Jpeg.mimeType,
        fileName = "photo.jpg",
        width = 100,
        height = 50,
        bytes = byteArrayOf(1, 2, 3),
    )

    @Test
    fun aNewSessionIsIdle() {
        val session = WeftMediaSession(WeftMediaSource.Picker, WeftImageTransform())

        assertSame(WeftMediaState.Idle, session.state.value)
    }

    @Test
    fun launchingProcessingAndCompletionFollowTheRequest() {
        val session = WeftMediaSession(WeftMediaSource.Picker, WeftImageTransform())
        val picked = image()

        session.markLaunching()
        assertSame(WeftMediaState.Launching, session.state.value)

        session.markProcessing(selectedCount = 1)
        assertEquals(WeftMediaState.Processing(1), session.state.value)

        session.finish(WeftMediaResult.Success(listOf(picked)))
        val completed = assertIs<WeftMediaState.Completed>(session.state.value)
        assertEquals(listOf(picked), completed.images)
    }

    @Test
    fun aDismissalIsCancelledRatherThanFailed() {
        val session = WeftMediaSession(WeftMediaSource.Camera, WeftImageTransform())

        session.markLaunching()
        session.finish(WeftMediaResult.Cancelled)

        assertSame(WeftMediaState.Cancelled, session.state.value)
    }

    @Test
    fun aFailureKeepsItsReasonForTheScreenToBranchOn() {
        val session = WeftMediaSession(WeftMediaSource.Picker, WeftImageTransform())
        val failure = WeftMediaFailure(
            reason = WeftMediaFailureReason.PermissionDenied,
            message = "The app cannot read the picked item.",
        )

        session.finish(WeftMediaResult.Failed(failure))

        val failed = assertIs<WeftMediaState.Failed>(session.state.value)
        assertEquals(failure, failed.failure)
    }

    @Test
    fun failBuildsAFailureFromAReasonAndMessage() {
        val session = WeftMediaSession(WeftMediaSource.Camera, WeftImageTransform())

        session.fail(WeftMediaFailureReason.CameraUnavailable, "This device reports no camera.")

        val failed = assertIs<WeftMediaState.Failed>(session.state.value)
        assertEquals(WeftMediaFailureReason.CameraUnavailable, failed.failure.reason)
        assertEquals("This device reports no camera.", failed.failure.message)
    }

    @Test
    fun aZeroSelectionIsRejectedInsteadOfShowingAnEmptyPick() {
        val session = WeftMediaSession(WeftMediaSource.Picker, WeftImageTransform())

        assertFailsWith<IllegalArgumentException> { session.markProcessing(selectedCount = 0) }
    }

    @Test
    fun aSuccessfulResultCannotBeEmpty() {
        assertFailsWith<IllegalArgumentException> {
            WeftMediaResult.Success(images = emptyList())
        }
    }

    @Test
    fun aStateFlowCanBeCollectedAcrossTransitions() = runTest {
        val session = WeftMediaSession(WeftMediaSource.Picker, WeftImageTransform())
        val observed = mutableListOf<WeftMediaState>()

        observed += session.state.value
        session.markLaunching()
        observed += session.state.value
        session.markProcessing(selectedCount = 2)
        observed += session.state.value
        session.finish(WeftMediaResult.Success(listOf(image("a"), image("b"))))
        observed += session.state.value

        assertEquals(
            listOf(
                WeftMediaState.Idle,
                WeftMediaState.Launching,
                WeftMediaState.Processing(2),
                WeftMediaState.Completed(listOf(image("a"), image("b"))),
            ),
            observed,
        )
    }
}
