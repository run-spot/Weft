package run.thespot.weft.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** What came back from a route that was opened with a result token. */
public sealed interface WeftNavResult<out T : Any> {
    /** The target delivered a value. */
    public data class Value<T : Any>(public val value: T) : WeftNavResult<T>

    /**
     * The request was released without a value: the token is unknown here (a screen restored after
     * the process died, a token already consumed), [WeftNavResultRegistry.cancel] was called, or
     * [WeftNavResultRegistry.cancelAll] ran.
     */
    public data object Cancelled : WeftNavResult<Nothing>

    /**
     * No value arrived within the caller's timeout. The request stays open: a later
     * `deliver` is still accepted and a later `await` still receives the value.
     */
    public data class TimedOut(public val timeoutMillis: Long) : WeftNavResult<Nothing>

    /**
     * The request settled without a usable value.
     *
     * @param reason a stable code: `type_mismatch` (a value of another type arrived) or
     *   `already_consumed` (a second awaiter lost the race for a one-shot token).
     */
    public data class Failed(public val reason: String) : WeftNavResult<Nothing>
}

/**
 * In-process channels for values travelling back down the back stack.
 *
 * Register one instance in the app graph (`@Single class AppNavResults : WeftNavResultRegistry()`,
 * the same shape as `AppNavigator : WeftNavController()`) and pass it to the screens that open a
 * result-bearing route. It is deliberately not a global object: two Weft runtimes in one process (a
 * preview, a test) must not share tokens.
 *
 * A token is single-shot: the first `await` that receives the value consumes it. All state is
 * mutated without locks, so `newToken`, `deliver`, `cancel`, and `cancelAll` must be called on the
 * thread that dispatches the composition (main), like `WeftNavController.publishBackStack`. An
 * `await` must be collected on that same dispatcher (`LaunchedEffect` and `viewModelScope` are).
 *
 * Tokens do not survive process death. A screen restored after the process was killed awaits a
 * token this registry never issued and receives [WeftNavResult.Cancelled] — the honest answer,
 * since the awaited value is gone. The token carries a per-instance random prefix, so a token
 * issued after a restart can never collide with a restored one.
 */
public open class WeftNavResultRegistry {
    private class Channel(val token: String) {
        val value: CompletableDeferred<Any> = CompletableDeferred()
        var claimed: Boolean = false
    }

    private val instanceId: String = buildString(INSTANCE_ID_LENGTH) {
        repeat(INSTANCE_ID_LENGTH) { append(HEX_DIGITS[Random.nextInt(HEX_DIGITS.length)]) }
    }
    private val channels: MutableMap<String, Channel> = mutableMapOf()
    private var issuedTokens: Long = 0L

    /** Creates a token and opens its channel. The value may arrive before anyone awaits it. */
    public fun newToken(): String {
        issuedTokens += 1L
        val token = "weft-nav-result-$instanceId-$issuedTokens"
        channels[token] = Channel(token)
        return token
    }

    /**
     * Suspends until [token] receives a value, then returns it.
     *
     * Cancelling the calling coroutine does not spend the token: the channel stays open and a later
     * [await] receives the value.
     */
    public suspend fun <T : Any> await(token: String, type: KClass<T>): WeftNavResult<T> {
        val channel = channels[token] ?: return WeftNavResult.Cancelled
        return settle(channel, channel.value.await(), type)
    }

    /**
     * As [await], but gives up after [timeoutMillis] and leaves the request open.
     *
     * @throws IllegalArgumentException when [timeoutMillis] is not positive.
     */
    public suspend fun <T : Any> await(
        token: String,
        type: KClass<T>,
        timeoutMillis: Long,
    ): WeftNavResult<T> {
        require(timeoutMillis > 0L) { "timeoutMillis must be positive." }
        val channel = channels[token] ?: return WeftNavResult.Cancelled
        val raw = withTimeoutOrNull(timeoutMillis) { channel.value.await() }
            ?: return WeftNavResult.TimedOut(timeoutMillis)
        return settle(channel, raw, type)
    }

    /** Delivers [value] to [token]. Returns `false` when the token is unknown or already settled. */
    public fun <T : Any> deliver(token: String, value: T): Boolean {
        val channel = channels[token] ?: return false
        if (channel.value.isCompleted) return false
        channel.value.complete(value)
        return true
    }

    /**
     * Releases [token] as [WeftNavResult.Cancelled]. Idempotent; a value that already arrived wins.
     *
     * When the value was already delivered, the channel stays open so its consumer still receives
     * [WeftNavResult.Value]; only a token that is still waiting is released.
     */
    public fun cancel(token: String) {
        val channel = channels[token] ?: return
        if (channel.value.isCompleted) return
        channels.remove(token)
        channel.value.complete(CANCELLED_SIGNAL)
    }

    /** Releases every open token; call it when the app's runtime goes away, not on each host dispose. */
    public fun cancelAll() {
        channels.keys.toList().forEach(::cancel)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> settle(channel: Channel, raw: Any, type: KClass<T>): WeftNavResult<T> {
        if (channel.claimed) return WeftNavResult.Failed(ALREADY_CONSUMED)
        channel.claimed = true
        channels.remove(channel.token)
        return when {
            raw === CANCELLED_SIGNAL -> WeftNavResult.Cancelled
            type.isInstance(raw) -> WeftNavResult.Value(raw as T)
            else -> WeftNavResult.Failed(TYPE_MISMATCH)
        }
    }

    private companion object {
        private const val INSTANCE_ID_LENGTH: Int = 12
        private const val HEX_DIGITS: String = "0123456789abcdef"
        private const val TYPE_MISMATCH: String = "type_mismatch"
        private const val ALREADY_CONSUMED: String = "already_consumed"
        private val CANCELLED_SIGNAL: Any = Any()
    }
}

/**
 * Delivers [value] and pops one route.
 *
 * Delivery comes first, so a stale token can never pop the user's screen: when the token is
 * unknown or already settled the stack is untouched and this returns `false`.
 *
 * @return `true` when the value was delivered **and** a route was popped. A delivered value whose
 *   pop was refused (the host detached between the two calls, or the child was the root) still
 *   reaches its awaiter; the stack simply stays as it is.
 */
public fun WeftNavController.popWithResult(
    registry: WeftNavResultRegistry,
    token: String,
    value: Any,
): Boolean {
    if (!registry.deliver(token, value)) return false
    return pop()
}

/**
 * Collects the result of [token] while this composition is alive.
 *
 * Re-keyed by [token], so a screen that opens two children in a row keeps working. It does **not**
 * cancel the request when the composition goes away by default: Navigation 3 disposes a covered
 * entry, and an Android configuration change recreates the whole composition, so cancelling here
 * would kill the request the screen is waiting for. The value stays buffered in the registry and is
 * received when the collector composes again. Abandoning a request is the app's call
 * (`registry.cancel(token)`).
 *
 * The collector's own lifetime still bounds the result: for a screen that must receive a value
 * across being covered or across rotation, keep the await in a ViewModel (see the class KDoc of
 * [WeftNavResultRegistry]) instead of in the screen.
 *
 * @param cancelOnDispose opt-in for the opposite lifetime: when `true`, leaving the composition
 *   releases the token as [WeftNavResult.Cancelled] (the behaviour of a collector that must not
 *   outlive its screen). The default is `false`, because a covered or rotated screen would
 *   otherwise lose the value it is waiting for.
 */
@Composable
public fun <T : Any> rememberWeftNavResult(
    registry: WeftNavResultRegistry,
    token: String,
    type: KClass<T>,
    cancelOnDispose: Boolean = false,
    onResult: (WeftNavResult<T>) -> Unit,
): Unit {
    val latestOnResult: (WeftNavResult<T>) -> Unit by rememberUpdatedState(onResult)
    LaunchedEffect(registry, token, type) {
        latestOnResult(registry.await(token, type))
    }
    if (cancelOnDispose) {
        DisposableEffect(registry, token) {
            onDispose { registry.cancel(token) }
        }
    }
}
