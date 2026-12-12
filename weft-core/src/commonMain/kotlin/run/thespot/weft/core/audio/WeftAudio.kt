package run.thespot.weft.core.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import run.thespot.weft.core.LocalWeft

/**
 * Resolves the installed audio engine for this composition.
 *
 * A screen reads the capability, never a provider type:
 *
 * ```kotlin
 * val audio = rememberWeftAudioEngine()
 * WeftButton(text = "Start", onClick = {
 *     audio.play(WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg")))
 * })
 * ```
 *
 * The result is keyed by the runtime, so a preview or a test that installs a
 * [WeftAudioRecordingEngine] gets the recorder, and a recomposition or a runtime rebuild resolves
 * the engine that is installed then.
 *
 * @throws run.thespot.weft.core.MissingWeftPluginException when no audio engine is installed. A
 *   preview or a UI test installs [WeftAudioRecordingEngine] the same way an app installs a real
 *   one.
 */
@Composable
public fun rememberWeftAudioEngine(): WeftAudioEngine {
    val weft = LocalWeft.current
    return remember(weft) { weft.get() }
}
