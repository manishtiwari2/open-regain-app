package org.openstudy.focus.ui.apps

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openstudy.focus.OpenStudyApp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** One launchable, non-system app shown in the picker. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

/**
 * Loads installed launchable non-system apps using Android package-visibility
 * queries (the manifest declares a `<queries>` intent for MAIN/LAUNCHER —
 * no QUERY_ALL_PACKAGES permission). Uninstalled/renamed packages are skipped
 * instead of crashing.
 */
class AppPickerViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as OpenStudyApp).container
    private val sessionStore = container.sessionStore

    private val _apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val apps: StateFlow<List<InstalledApp>> = _apps.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selected = MutableStateFlow(sessionStore.snapshot().blockedPackages)
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _loading.value = true
            _apps.value = withContext(Dispatchers.IO) { loadLaunchableApps() }
            _loading.value = false
        }
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun toggle(packageName: String) {
        val next = _selected.value.toMutableSet().apply {
            if (!add(packageName)) remove(packageName)
        }
        _selected.value = next
        sessionStore.setBlockedPackages(next)
    }

    fun selectAllVisible(visible: List<InstalledApp>) {
        val next = _selected.value.toMutableSet().apply { addAll(visible.map { it.packageName }) }
        _selected.value = next
        sessionStore.setBlockedPackages(next)
    }

    fun clearSelection() {
        _selected.value = emptySet()
        sessionStore.setBlockedPackages(emptySet())
    }

    private fun loadLaunchableApps(): List<InstalledApp> {
        val context = getApplication<Application>()
        val pm = context.packageManager
        val ownPackage = context.packageName

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homePackage = runCatching { pm.resolveActivity(homeIntent, 0) }
            .getOrNull()?.activityInfo?.packageName

        val activities = runCatching { pm.queryIntentActivities(launcherIntent, 0) }
            .getOrDefault(emptyList())

        return activities.asSequence()
            .mapNotNull { info ->
                runCatching { info.activityInfo }.getOrNull()
            }
            .distinctBy { it.packageName }
            .filter { it.packageName != ownPackage }
            .filter { it.packageName != homePackage }
            .filter { activityInfo ->
                val flags = activityInfo.applicationInfo?.flags ?: 0
                // Non-system apps only: exclude preinstalled system apps and
                // updated system apps (Settings and the launcher live there).
                (flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0
            }
            .mapNotNull { activityInfo ->
                val pkg = activityInfo.packageName
                val label = runCatching {
                    activityInfo.loadLabel(pm)?.toString()?.trim().orEmpty()
                }.getOrDefault("").ifEmpty { pkg }
                val icon = runCatching {
                    activityInfo.loadIcon(pm)?.toBitmap(96, 96)?.asImageBitmap()
                }.getOrNull()
                InstalledApp(packageName = pkg, label = label, icon = icon)
            }
            .sortedWith(compareBy({ it.label.lowercase() }, { it.packageName }))
            .toList()
    }
}
