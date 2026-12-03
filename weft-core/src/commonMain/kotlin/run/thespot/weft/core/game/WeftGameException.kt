package run.thespot.weft.core.game

/**
 * Failure raised by a game engine adapter or by a controller call that the current state forbids.
 *
 * The message is written for a developer reading a crash report: it names the platform step that
 * failed and what the app must configure. It never carries a credential or player data.
 *
 * Engine leaves subtype it (`UnityGameException`) so an app can catch one engine's failures without
 * catching every controller error.
 */
public open class WeftGameException(
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)
