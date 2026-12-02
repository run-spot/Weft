package run.thespot.weft.demo.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import org.koin.core.annotation.Factory
import run.thespot.weft.demo.CapabilityStatusPage
import run.thespot.weft.demo.LoginRoute
import run.thespot.weft.navigation.WeftNavEntry
import run.thespot.weft.navigation.WeftNavRoute
import run.thespot.weft.navigation.weftNavRoute

@Factory(binds = [WeftNavEntry::class])
public class LoginNavEntry : WeftNavEntry {
    override val routes: List<WeftNavRoute<out NavKey>> = listOf(weftNavRoute<LoginRoute>())

    override fun install(scope: EntryProviderScope<NavKey>): Unit {
        scope.addEntryProvider(clazz = LoginRoute::class, metadata = emptyMap()) { _: LoginRoute ->
            CapabilityStatusPage(
                title = "Login",
                artifact = "run.thespot.weft:weft-login",
                milestone = "M0 · build and publication scaffold",
                message = "This module does not expose a sign-in API yet, so there is no login flow to run in the demo.",
            )
        }
    }
}
