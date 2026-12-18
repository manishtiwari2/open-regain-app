package org.openstudy.focus.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import org.openstudy.focus.data.prefs.ThemeMode

// Original palette: a calm "study desk" green with warm accents.
private val LightPrimary = Color(0xFF176B4D)
private val LightOnPrimary = Color(0xFFFFFFFF)
private val LightPrimaryContainer = Color(0xFFA8F2CE)
private val LightOnPrimaryContainer = Color(0xFF002117)
private val LightSecondary = Color(0xFF4C6358)
private val LightBackground = Color(0xFFF6FBF5)
private val LightSurface = Color(0xFFFBFDF9)
private val LightSurfaceVariant = Color(0xFFDDE5DD)

private val DarkPrimary = Color(0xFF8DD5B3)
private val DarkOnPrimary = Color(0xFF003826)
private val DarkPrimaryContainer = Color(0xFF00523A)
private val DarkOnPrimaryContainer = Color(0xFFA8F2CE)
private val DarkSecondary = Color(0xFFB2CCBE)
private val DarkBackground = Color(0xFF101512)
private val DarkSurface = Color(0xFF121A16)
private val DarkSurfaceVariant = Color(0xFF414943)

private val LightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    background = LightBackground,
    onBackground = Color(0xFF191C1A),
    surface = LightSurface,
    onSurface = Color(0xFF191C1A),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF414943),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    background = DarkBackground,
    onBackground = Color(0xFFE1E3DF),
    surface = DarkSurface,
    onSurface = Color(0xFFE1E3DF),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFC1C9C1),
    error = Color(0xFFFFB4AB),
)

/**
 * App theme. Supports light, dark and system modes; when following the system
 * on Android 12+ the platform dynamic color palette is used.
 */
@Composable
fun OpenStudyFocusTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val dynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && mode == ThemeMode.SYSTEM ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content,
    )
}
