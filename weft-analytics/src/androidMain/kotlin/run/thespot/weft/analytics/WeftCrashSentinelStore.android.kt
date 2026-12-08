package run.thespot.weft.analytics

import android.content.Context
import android.content.SharedPreferences

/**
 * The Android sentinel store: one boolean in the module's private [SharedPreferences] file.
 *
 * A missing context falls back to memory, so the sentinel still runs in a test; it simply cannot
 * report a crash that happened before the process started.
 */
internal class AndroidWeftCrashSentinelStore(
    private val preferences: SharedPreferences,
    private val key: String,
) : WeftCrashSentinelStore {
    override fun wasSessionOpen(): Boolean = preferences.getBoolean(key, false)

    override fun openSession(): Unit = preferences.edit().putBoolean(key, true).apply()

    override fun closeSession(): Unit = preferences.edit().putBoolean(key, false).apply()
}

/** The fallback store for a build that never called the module's initialize function. */
internal class InMemoryWeftCrashSentinelStore : WeftCrashSentinelStore {
    private var open: Boolean = false

    override fun wasSessionOpen(): Boolean = open

    override fun openSession() {
        open = true
    }

    override fun closeSession() {
        open = false
    }
}

public actual fun createWeftCrashSentinelStore(name: String): WeftCrashSentinelStore {
    val context = weftAnalyticsApplicationContext() ?: return InMemoryWeftCrashSentinelStore()
    val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    return AndroidWeftCrashSentinelStore(preferences, name)
}

private const val PREFERENCES_NAME: String = "weft.analytics"
