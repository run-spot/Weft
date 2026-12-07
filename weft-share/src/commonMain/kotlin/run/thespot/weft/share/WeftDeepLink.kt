package run.thespot.weft.share

import androidx.navigation3.runtime.NavKey
import kotlin.reflect.KClass

/** How the handler applies a resolved route to the back stack. */
public enum class WeftDeepLinkMode {
    /** Push the route on top of the current stack, so back returns to where the user was. */
    Push,

    /** Clear the stack and make the route its root; for a password reset or an invitation. */
    ReplaceRoot,
}

/**
 * One deep link a feature declares: the shape it answers and how it becomes a route.
 *
 * The feature builds the route itself, so the module never names another feature's routes. [route]
 * may return `null` when the pattern matched but the values cannot build a route, which the resolver
 * reports as [WeftDeepLinkFailure.InvalidParameter] rather than as a crash.
 *
 * @param pattern the link shape this entry answers.
 * @param routeClass the route type, used for diagnostics and duplicate detection.
 * @param mode whether the route is pushed or replaces the root.
 * @param route builds the route from the bound parameters.
 */
public class WeftDeepLink<T : NavKey>(
    public val pattern: WeftLinkPattern,
    public val routeClass: KClass<T>,
    public val mode: WeftDeepLinkMode = WeftDeepLinkMode.Push,
    public val route: (WeftLinkParameters) -> T?,
)

/** Declares a deep link for the reified route type [T]. */
public inline fun <reified T : NavKey> weftDeepLink(
    pattern: WeftLinkPattern,
    mode: WeftDeepLinkMode = WeftDeepLinkMode.Push,
    noinline route: (WeftLinkParameters) -> T?,
): WeftDeepLink<T> = WeftDeepLink(pattern, T::class, mode, route)

/**
 * Where a feature publishes the deep links it answers.
 *
 * The collection rule is the one `WeftNavEntry` already uses: a feature annotates an implementation
 * with Koin's `@Factory(binds = [WeftDeepLinkEntry::class])` and the app collects every
 * implementation with `koin.getAll<WeftDeepLinkEntry>()`, so the app never names a feature module.
 */
public interface WeftDeepLinkEntry {
    /** The links this feature answers. */
    public val deepLinks: List<WeftDeepLink<out NavKey>>
}
