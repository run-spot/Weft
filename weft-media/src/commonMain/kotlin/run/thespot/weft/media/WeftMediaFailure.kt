package run.thespot.weft.media

/** Why a pick or a capture did not produce an image. */
public enum class WeftMediaFailureReason {
    /** The platform has no picker or camera to present, for example a Desktop window. */
    Unsupported,

    /** The platform has the capability but this build or screen cannot reach it. */
    NotConfigured,

    /** The requested [WeftImageFormat] cannot be encoded on this platform. */
    UnsupportedFormat,

    /** The app lacks the platform permission the presentation needs. */
    PermissionDenied,

    /** The device reports no camera, for example a simulator. */
    CameraUnavailable,

    /** The bytes could not be decoded as an image. */
    CouldNotDecode,

    /** The platform reported a failure the module does not classify further. */
    PlatformFailure,
}

/**
 * A typed media failure.
 *
 * @param reason the normalized reason a screen can branch on.
 * @param message diagnostic text for logs and the developer, not for the end user.
 */
public data class WeftMediaFailure(
    public val reason: WeftMediaFailureReason,
    public val message: String,
) {
    init {
        require(message.isNotBlank()) { "message must not be blank" }
    }
}

/** A failure raised by a processor or a launcher that cannot complete its call. */
public class WeftMediaException(
    public val reason: WeftMediaFailureReason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** This exception as the value a [WeftMediaResult.Failed] carries. */
    internal fun toFailure(): WeftMediaFailure =
        WeftMediaFailure(reason = reason, message = this.message ?: reason.name)
}

/** Converts an unexpected platform failure into a branchable [WeftMediaException]. */
internal fun Throwable.asWeftMediaException(): WeftMediaException = when (this) {
    is WeftMediaException -> this
    else -> WeftMediaException(
        reason = WeftMediaFailureReason.PlatformFailure,
        message = this.message ?: "The media operation failed without a message.",
        cause = this,
    )
}
