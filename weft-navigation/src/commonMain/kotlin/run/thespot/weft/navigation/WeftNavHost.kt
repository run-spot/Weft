package run.thespot.weft.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlin.reflect.KClass
import kotlinx.serialization.KSerializer
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/**
 * Renders the app's Navigation 3 host from feature-provided [entries].
 *
 * Each route is registered by its feature's [WeftNavEntry]. The route serializer configuration is
 * derived from those contributions unless [configuration] is supplied explicitly. An optional
 * [controller] is attached to the saved back stack for the lifetime of this host.
 *
 * @param entries feature contributions collected by the app composition root.
 * @param startRoute initial route used when no saved back stack is restored.
 * @param modifier modifier applied to the Navigation 3 display.
 * @param controller optional controller made available to feature entries by dependency injection.
 * @param configuration saved-state configuration, defaulted from the feature route contributions.
 * @param entryDecorators decorators applied to every navigation entry.
 * @param transitionSpec transition used when a route is pushed.
 * @param popTransitionSpec transition used when a route is popped.
 * @param predictivePopTransitionSpec transition used for predictive back gestures.
 * @param onBack callback invoked after the host handles a back action.
 */
@Composable
public fun WeftNavHost(
    entries: List<WeftNavEntry>,
    startRoute: NavKey,
    modifier: Modifier = Modifier,
    controller: WeftNavController? = null,
    configuration: SavedStateConfiguration = remember(entries) { weftNavConfiguration(entries) },
    entryDecorators: List<NavEntryDecorator<NavKey>> = weftDefaultEntryDecorators(),
    transitionSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = WeftNavTransitions.pushSpec,
    popTransitionSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = WeftNavTransitions.popSpec,
    predictivePopTransitionSpec: WeftPredictivePopTransitionSpec = weftPlatformPredictivePopTransitionSpec(),
    onBack: () -> Unit = {},
): Unit {
    val backStack = rememberNavBackStack(configuration, startRoute)

    DisposableEffect(controller, backStack) {
        controller?.attach(backStack)
        onDispose {
            controller?.detach(backStack)
        }
    }
    LaunchedEffect(controller, backStack) {
        val navController = controller ?: return@LaunchedEffect
        // The host's own back handling edits the stack without going through the controller, so
        // publish the stack the composition reads. `SideEffect` below stays as a fallback.
        snapshotFlow { backStack.toList() }.collect { routes ->
            navController.publishBackStack(routes)
        }
    }
    SideEffect {
        controller?.synchronizeCurrentRoute(backStack)
    }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        entryDecorators = entryDecorators,
        onBack = {
            if (backStack.size > 1) backStack.removeLastOrNull()
            onBack()
        },
        transitionSpec = transitionSpec,
        popTransitionSpec = popTransitionSpec,
        predictivePopTransitionSpec = predictivePopTransitionSpec,
        entryProvider = entryProvider {
            entries.forEach { entry -> entry.install(this) }
        },
    )
}

/**
 * Creates the standard saved-state and ViewModel stores for Navigation 3 entries.
 *
 * @return decorators that retain saveable state and ViewModels while entries are on the back stack.
 */
@Composable
public fun weftDefaultEntryDecorators(): List<NavEntryDecorator<NavKey>> = listOf(
    rememberSaveableStateHolderNavEntryDecorator(),
    rememberViewModelStoreNavEntryDecorator(),
)

/**
 * Builds the polymorphic saved-state serializer configuration from feature entry contributions.
 *
 * Every contribution must register at least one route, and an app must contribute at least one
 * route overall. Duplicate route classes are registered once.
 *
 * @param entries feature contributions whose route keys need saved-state serializers.
 * @return a configuration that can restore any contributed [NavKey] route.
 * @throws IllegalArgumentException if there are no entries or any entry contributes no routes.
 */
public fun weftNavConfiguration(entries: Iterable<WeftNavEntry>): SavedStateConfiguration {
    val entryList = entries.toList()
    require(entryList.isNotEmpty()) {
        "Weft navigation requires at least one entry with at least one route."
    }

    val routesByEntry = entryList.map { it.routes }
    routesByEntry.forEachIndexed { index, routes ->
        require(routes.isNotEmpty()) {
            "Weft navigation entry at index $index must contribute at least one route."
        }
    }

    val routes = routesByEntry.flatten().distinctBy { it.keyClass }
    return SavedStateConfiguration {
        serializersModule = SerializersModule {
            polymorphic(NavKey::class) {
                routes.forEach { route -> registerRoute(route) }
            }
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun PolymorphicModuleBuilder<NavKey>.registerRoute(route: WeftNavRoute<out NavKey>) {
    subclass(route.keyClass as KClass<NavKey>, route.serializer as KSerializer<NavKey>)
}
