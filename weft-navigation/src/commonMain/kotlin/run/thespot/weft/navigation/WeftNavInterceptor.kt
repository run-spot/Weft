package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey

/** Where a navigation request came from. An interceptor may decide per origin. */
public enum class WeftNavOrigin {
    /** A feature's own `push`/`replaceAll`/`replaceCurrent` from a screen. This is the default. */
    Feature,

    /** A link the app received; `weft-share`'s handler passes this. */
    DeepLink,

    /**
     * A route a push notification carried.
     *
     * No Weft module produces this today: `weft-push` does not depend on navigation, and the deep-link
     * handler applies notification routes as [DeepLink]. It exists for an app that applies a
     * notification's route itself and wants its interceptor to tell the two apart.
     */
    Push,

    /** The host itself, and the origin a [WeftNavInterception.Redirect] target defaults to. */
    Host,
}

/** What an interceptor decided about one navigation request. */
public sealed interface WeftNavInterception {
    /** The route may enter the back stack as asked. */
    public data object Allow : WeftNavInterception

    /**
     * Navigate to [route] instead, for example a sign-in screen.
     *
     * The original request is dropped, not queued: the app keeps it in a field of its own if it means
     * to open it after the condition is met (see the [WeftNavInterceptor] KDoc).
     *
     * @param origin where the replacement came from; [WeftNavOrigin.Host] by default, so a sign-in
     *   screen pushed this way is not mistaken for the user's own navigation.
     */
    public data class Redirect(
        public val route: NavKey,
        public val origin: WeftNavOrigin = WeftNavOrigin.Host,
    ) : WeftNavInterception

    /**
     * Refuse the request. The back stack does not change and [WeftNavController.lastRefusal] records it.
     *
     * @param reason a stable, low-cardinality code the app can log or branch on (`vault_locked`,
     *   `signed_out`, `feature_disabled`) — not user-facing text.
     */
    public data class Refuse(public val reason: String) : WeftNavInterception
}

/**
 * A synchronous veto or rewrite applied before a route enters the back stack.
 *
 * It exists for the conditions an app already owns and can answer without suspending: a signed-out
 * session, onboarding not finished, a vault that is locked, a feature the build disabled. A check that
 * must wait for a prompt or a network call does not belong here — a deep link has
 * `weft-share`'s `WeftDeepLinkGuard` for that, and a screen-scoped condition can refuse and keep the
 * route itself:
 *
 * ```kotlin
 * class VaultInterceptor(private val vault: VaultLock) : WeftNavInterceptor {
 *     override fun intercept(route: NavKey, origin: WeftNavOrigin): WeftNavInterception =
 *         if (route in vault.guarded && !vault.isOpen) {
 *             vault.pendingRoute = route          // the app's own field
 *             WeftNavInterception.Refuse("vault_locked")
 *         } else {
 *             WeftNavInterception.Allow
 *         }
 * }
 * ```
 *
 * Rules: it runs on the caller's thread, before the stack changes; it must not block, suspend, throw
 * for a condition it can answer, or call back into the controller (`push`, `pop`, `replaceAll`,
 * `replaceCurrent`). A throwing interceptor's exception reaches the caller and leaves the stack
 * unchanged.
 */
public fun interface WeftNavInterceptor {
    /** Decides whether [route], reached from [origin], may enter the back stack. */
    public fun intercept(route: NavKey, origin: WeftNavOrigin): WeftNavInterception
}

/** A request an interceptor did not let through unchanged, recorded in `WeftNavController.lastRefusal`. */
public sealed interface WeftNavRefusal {
    /** An interceptor refused [route]; [reason] is the code the interceptor returned. */
    public data class Refused(
        public val route: NavKey,
        public val reason: String,
        public val origin: WeftNavOrigin,
    ) : WeftNavRefusal

    /** An interceptor replaced [from] with [to]; the stack holds the replacement. */
    public data class Redirected(
        public val from: NavKey,
        public val to: NavKey,
        public val origin: WeftNavOrigin,
    ) : WeftNavRefusal
}
