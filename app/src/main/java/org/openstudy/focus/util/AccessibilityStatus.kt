package org.openstudy.focus.util

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import org.openstudy.focus.service.FocusAccessibilityService

/**
 * Detects whether the user has manually enabled OpenStudy Focus's
 * Accessibility Service. Two independent checks are used because settings
 * screens differ between manufacturers:
 * 1. Android's secure settings list of enabled services.
 * 2. AccessibilityManager's list of running services.
 */
object AccessibilityStatus {

    fun isEnabled(context: Context): Boolean {
        val expected = ComponentName(context, FocusAccessibilityService::class.java)
        val expectedFlat = expected.flattenToString()

        // Check 1: ENABLED_ACCESSIBILITY_SERVICES (colon-separated components).
        val enabledList = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
        if (!enabledList.isNullOrEmpty()) {
            val found = enabledList.split(':').any { entry ->
                val trimmed = entry.trim()
                trimmed.equals(expectedFlat, ignoreCase = true) ||
                    trimmed.equals(expected.flattenToShortString(), ignoreCase = true)
            }
            if (found) return true
        }

        // Check 2: ask AccessibilityManager directly.
        return try {
            val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE)
                as android.view.accessibility.AccessibilityManager
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { info -> info.resolveInfo?.serviceInfo?.packageName == expected.packageName }
        } catch (_: Exception) {
            false
        }
    }
}
