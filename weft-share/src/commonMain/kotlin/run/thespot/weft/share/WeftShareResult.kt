package run.thespot.weft.share

/**
 * What the system share sheet reported.
 *
 * The model only carries what a platform can actually observe, because the alternative — reporting
 * [Completed] for every path — would make a screen's success message a lie on Android. A platform
 * that cannot observe the hand-off says [HandedOff]; one that can says [Completed], and a user who
 * closes the sheet is [Cancelled], never [Failed].
 */
public sealed interface WeftShareResult {
    /** The user chose a target and the platform reported the share as finished (iOS, Web). */
    public data object Completed : WeftShareResult

    /**
     * The sheet handed the content to a target, which is as much as the platform can tell.
     *
     * Android never reports whether the target actually sent anything, so this is the honest value
     * for it; [WeftShareLauncher.share] documents it and no screen may claim "sent" from it.
     *
     * @param target the chosen component, `package/class`, when the platform reported one.
     */
    public data class HandedOff(public val target: String? = null) : WeftShareResult

    /** The user dismissed the sheet without handing the content to a target. */
    public data object Cancelled : WeftShareResult

    /**
     * The platform has no system sheet, so the content went to the clipboard instead.
     *
     * Desktop reports this for text and links, and so does a browser without `navigator.share`.
     *
     * @param fields which parts of the request reached the clipboard.
     */
    public data class CopiedToClipboard(
        public val fields: Set<WeftShareClipboardField>,
    ) : WeftShareResult

    /** The platform cannot do what the request asks; nothing was presented. */
    public data class Unavailable(public val failure: WeftShareFailure) : WeftShareResult

    /** The platform tried and failed. */
    public data class Failed(public val failure: WeftShareFailure) : WeftShareResult
}

/** A part of a request that can reach the clipboard on a platform without a share sheet. */
public enum class WeftShareClipboardField {
    Text,
    Link,
    Files,
}

/** Why a share could not run. */
public enum class WeftShareFailureReason {
    /** The platform or browser does not expose the API at all. */
    Unsupported,

    /** The platform has the capability, but this build cannot reach it (no activity, no presenter). */
    NotConfigured,

    /** The platform refused the presentation for a permission reason. */
    PermissionDenied,

    /** The content is larger than the adapter's limit; nothing is truncated silently. */
    FileTooLarge,

    /** The target cannot take this file type, for example a browser `canShare` result of `false`. */
    MimeUnsupported,

    /** The request carries no content to share. */
    EmptyContent,

    /** The platform API threw. */
    Platform,
}

/**
 * A typed share failure.
 *
 * @param reason the normalized reason a screen can branch on.
 * @param message diagnostic text for logs and the developer, not for the end user.
 * @param cause the platform exception, when one caused the failure.
 */
public class WeftShareFailure(
    public val reason: WeftShareFailureReason,
    public val message: String,
    public val cause: Throwable? = null,
) {
    init {
        require(message.isNotBlank()) { "message must not be blank" }
    }

    override fun toString(): String =
        "WeftShareFailure(reason=$reason, message=$message)"
}
