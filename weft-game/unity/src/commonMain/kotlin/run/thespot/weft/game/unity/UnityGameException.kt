package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameException

/**
 * Failure raised by the Unity adapters.
 *
 * The message names the missing piece the app must add - the `unityLibrary` module, the
 * `UnityFramework` bridge, or a player method - because this error is what a developer sees first
 * when a Unity export was not wired into the app.
 */
public class UnityGameException(
    message: String,
    cause: Throwable? = null,
) : WeftGameException(message, cause)

/**
 * Message this failure can show in a state, or [fallback] when it has none.
 *
 * [run.thespot.weft.core.game.WeftGameState.Error] rejects a blank message, so an exception with no
 * message must not turn an error report into a second crash.
 */
internal fun Throwable.usableMessage(fallback: String): String =
    message?.takeIf { it.isNotBlank() } ?: fallback
