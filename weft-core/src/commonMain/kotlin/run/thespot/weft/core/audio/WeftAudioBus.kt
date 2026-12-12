package run.thespot.weft.core.audio

/**
 * Mixer bus a sound is played on.
 *
 * A bus is the unit a screen mixes: it carries one gain, and it is what a duck targets. The four
 * buses follow how a game and an app actually layer sound, so a screen never has to reason about
 * individual voices:
 *
 * - [Ui] - taps, toggles, confirmations. Short, always audible, never ducked.
 * - [Sfx] - world and interface effects: impacts, pickups, engine and surface loops.
 * - [Music] - the soundtrack. The bus a voice-over or a pause menu ducks.
 * - [Voice] - speech, a tutorial narrator, a call. When it plays, [Music] and [Sfx] duck.
 *
 * An engine reports a default gain for every bus at [WeftAudioEngine.busGain], and a screen that
 * sets one changes it for the whole runtime: a settings screen writes the same value a game reads.
 */
public enum class WeftAudioBus {
    /** Interface feedback: taps, toggles, confirmations. */
    Ui,

    /** Effects and parameterised loops: impacts, pickups, engine RPM, surface noise. */
    Sfx,

    /** The soundtrack. */
    Music,

    /** Speech: a narrator, a tutorial line, a call. */
    Voice,
}
