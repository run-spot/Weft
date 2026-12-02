package run.thespot.weft.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import kotlin.reflect.KClass

/**
 * A route key together with the serializer that restores it from saved state.
 *
 * Navigation 3 needs every `NavKey` subtype in the polymorphic serializers module, and a feature
 * contributes those entries without the app naming its routes. Use [weftNavRoute] to build one:
 *
 * ```kotlin
 * override val routes: List<WeftNavRoute<out NavKey>> =
 *     listOf(weftNavRoute<RecordsRoute>(), weftNavRoute<RecordDetailRoute>())
 * ```
 *
 * @param keyClass the concrete route class, also used as the polymorphic registration key.
 * @param serializer the `@Serializable` serializer generated for [keyClass].
 */
public class WeftNavRoute<T : NavKey>(
    public val keyClass: KClass<T>,
    public val serializer: KSerializer<T>,
)

/** Builds the route registration for the serializable route key [T]. */
public inline fun <reified T : NavKey> weftNavRoute(): WeftNavRoute<T> =
    WeftNavRoute(T::class, serializer())
