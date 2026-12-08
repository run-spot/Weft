package run.thespot.weft.demo.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.koin.core.annotation.Single

/**
 * A lock the demo app owns, unlocked only after a biometric prompt succeeded.
 *
 * `weft-biometrics` reports presence; it owns no policy. This class is the app's policy in the
 * smallest honest form: the vault starts locked, and only a screen that received
 * `BiometricResult.Succeeded` calls [unlock]. A screen can read [isLocked] from any route, which is
 * the shape a deep-link guard needs later.
 */
@Single
public class DemoVaultLock {
    /** Whether the demo vault is locked right now. */
    public var isLocked: Boolean by mutableStateOf(true)
        private set

    /** Unlocks the vault. Call it only after a successful platform prompt. */
    public fun unlock() {
        isLocked = false
    }

    /** Locks the vault again. */
    public fun lock() {
        isLocked = true
    }
}
