package run.thespot.weft.core.audio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp

/**
 * Design-time tour of the audio contract.
 *
 * A preview cannot open a device audio session, so this installs [WeftAudioRecordingEngine]: the
 * same runtime, the same composable, and the same cue an app plays on a tap, recorded instead of
 * heard. It keeps both halves reviewable without a device - that a screen reaches the engine through
 * [rememberWeftAudioEngine] alone, and that a cue is a value the screen owns.
 */
@Preview
@Composable
private fun WeftAudioPreview() {
    // WEFT_ALLOW_MANUAL_WEFT_INSTALL: a preview installs a recording engine because no app runtime exists here.
    val weft = remember { Weft { install(WeftAudioRecordingPlugin()) } }
    WeftApp(weft) {
        val audio = rememberWeftAudioEngine()
        Box(modifier = Modifier.padding(12.dp)) {
            BasicText(
                text = "Tap to play ${audio.id}",
                modifier = Modifier.clickable {
                    audio.play(WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg")))
                },
            )
        }
    }
}
