package run.thespot.weft.ads

/** Why an ad request did not produce a fillable ad. */
public enum class WeftAdFailureReason {
    /** No ad unit ID, SDK initialization, or provider reached this placement. */
    NotConfigured,

    /** The platform has no ad network for this format, so the surface stays empty. */
    Unsupported,

    /** The network answered but had no ad to return. */
    NoFill,

    /** The device could not reach the ad network. */
    Network,

    /** The request itself was rejected, for example because the unit or the app ID is wrong. */
    InvalidRequest,

    /** Consent is missing for the region, so no request may be sent. */
    ConsentRequired,

    /** The ad SDK reported an internal failure. */
    PlatformFailure,
}

/**
 * A typed ad failure.
 *
 * @param reason the normalized reason a screen can branch on.
 * @param message diagnostic text from the platform SDK, suitable for logs, not for the user.
 * @param code the vendor's numeric error code when it reported one.
 */
public data class WeftAdFailure(
    public val reason: WeftAdFailureReason,
    public val message: String,
    public val code: Int? = null,
) {
    init {
        require(message.isNotBlank()) { "message must not be blank" }
    }
}

/** A failure raised as an exception by a controller that cannot complete a direct call. */
public class WeftAdException(
    public val reason: WeftAdFailureReason,
    message: String,
    public val code: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Maps the numeric load-error code that the Google Mobile Ads SDK shares on Android and iOS.
 *
 * Android documents the codes as `AdRequest.ERROR_CODE_*` and iOS as `GADErrorCode`; both use the
 * same first four values, so one mapping keeps the two adapters from drifting.
 */
public fun weftAdFailureReasonFor(code: Int): WeftAdFailureReason = when (code) {
    0 -> WeftAdFailureReason.PlatformFailure
    1 -> WeftAdFailureReason.InvalidRequest
    2 -> WeftAdFailureReason.Network
    3 -> WeftAdFailureReason.NoFill
    else -> WeftAdFailureReason.PlatformFailure
}

internal fun WeftAdFailure.asException(): WeftAdException =
    WeftAdException(reason = reason, message = message, code = code)

internal fun Throwable.toPlatformAdFailure(message: String): WeftAdFailure = WeftAdFailure(
    reason = WeftAdFailureReason.PlatformFailure,
    message = "$message: ${this::class.simpleName ?: "unknown error"}",
)
