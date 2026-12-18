package org.openstudy.focus.data.prefs

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Theme preference: follow the system, or force light/dark. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Small preferences store for app settings that are not session state.
 * Everything is local; nothing is synced anywhere.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    private val _themeMode = MutableStateFlow(readThemeMode())

    val themeMode: ThemeMode
        get() = _themeMode.value

    /** Observable theme mode so the UI recomposes immediately on change. */
    val themeModeFlow: StateFlow<ThemeMode> = _themeMode

    private fun readThemeMode(): ThemeMode =
        prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    /** Wipes every preference managed by this store (used by "clear all data"). */
    fun reset() {
        prefs.edit().clear().commit()
    }

    companion object {
        private const val PREFS_NAME = "settings"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
