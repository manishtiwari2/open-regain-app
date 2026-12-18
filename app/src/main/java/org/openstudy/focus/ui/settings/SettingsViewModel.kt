package org.openstudy.focus.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openstudy.focus.OpenStudyApp
import org.openstudy.focus.data.prefs.ThemeMode
import org.openstudy.focus.util.AccessibilityStatus

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as OpenStudyApp).container

    val themeMode = container.settingsStore.themeModeFlow

    private val _accessibilityEnabled = MutableStateFlow(false)
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _dataCleared = MutableStateFlow(false)
    val dataCleared: StateFlow<Boolean> = _dataCleared.asStateFlow()

    init {
        refreshAccessibilityStatus()
    }

    fun refreshAccessibilityStatus() {
        viewModelScope.launch {
            _accessibilityEnabled.value = AccessibilityStatus.isEnabled(getApplication())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        container.settingsStore.setThemeMode(mode)
    }

    /**
     * Wipes every piece of local app data: Room database (sessions + exam),
     * session state and preferences. Does NOT touch the system Accessibility
     * Service toggle (only the user can change that in Android Settings).
     */
    fun clearAllData() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.database.focusSessionDao().deleteAll()
                container.database.examDao().delete()
                container.sessionStore.clearSession()
                container.sessionStore.setBlockedPackages(emptySet())
                container.settingsStore.reset()
            }
            _dataCleared.value = true
        }
    }

    fun acknowledgeDataCleared() {
        _dataCleared.value = false
    }

    fun appVersionName(): String = try {
        val context = getApplication<Application>()
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
    } catch (_: Exception) {
        "1.0.0"
    }
}
