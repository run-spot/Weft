package run.thespot.weft.core.game

/**
 * One message on the bidirectional bridge between Weft code and a game engine.
 *
 * The shape is the lowest common denominator the game runtimes share. Unity's
 * `UnitySendMessage(target, method, payload)` takes exactly one game object, one method, and one
 * string, so a message keeps those three fields instead of a typed payload. An app that needs
 * structured data serializes it into [payload] and documents the schema on both sides.
 *
 * Outbound messages are sent with [WeftGameController.sendMessage]; inbound messages reach the app
 * through [WeftGameController.messages].
 *
 * @param target engine object that receives the message, for example a Unity game object name.
 * @param method function to invoke on [target].
 * @param payload single string argument, empty when the method takes none.
 */
public data class WeftGameMessage(
    public val target: String,
    public val method: String,
    public val payload: String = "",
) {
    init {
        require(target.isNotBlank()) { "A game message needs a target." }
        require(method.isNotBlank()) { "A game message needs a method." }
    }
}
