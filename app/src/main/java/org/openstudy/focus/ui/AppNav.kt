package org.openstudy.focus.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import org.openstudy.focus.OpenStudyApp
import org.openstudy.focus.ui.icons.AppIcons
import org.openstudy.focus.ui.apps.AppPickerScreen
import org.openstudy.focus.ui.home.HomeScreen
import org.openstudy.focus.ui.onboarding.OnboardingScreen
import org.openstudy.focus.ui.settings.SettingsScreen
import org.openstudy.focus.ui.stats.StatsScreen
import org.openstudy.focus.ui.theme.OpenStudyFocusTheme

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val APPS = "apps"
    const val STATS = "stats"
    const val SETTINGS = "settings"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val tabs = listOf(
    BottomTab(Routes.HOME, "Focus", AppIcons.Timer),
    BottomTab(Routes.APPS, "Apps", AppIcons.Widgets),
    BottomTab(Routes.STATS, "Stats", AppIcons.BarChart),
    BottomTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

/**
 * Root composable: theme + navigation + bottom bar.
 * The start destination depends on whether onboarding was completed.
 */
@Composable
fun AppNav() {
    val context = LocalContext.current
    val app = context.applicationContext as OpenStudyApp
    val container = app.container

    val themeMode by container.settingsStore.themeModeFlow.collectAsState()
    OpenStudyFocusTheme(mode = themeMode) {
        val navController = rememberNavController()
        val startDestination =
            if (container.settingsStore.onboardingDone) Routes.HOME else Routes.ONBOARDING

        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val showBottomBar = tabs.any { it.route == currentRoute }

        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        modifier = Modifier.semantics {
                                            contentDescription = tab.label
                                        },
                                    )
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(padding),
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        onDone = {
                            container.settingsStore.onboardingDone = true
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.HOME) {
                    HomeScreen(
                        onNavigateToApps = { navController.navigate(Routes.APPS) },
                    )
                }
                composable(Routes.APPS) { AppPickerScreen() }
                composable(Routes.STATS) { StatsScreen() }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onNavigateHome = {
                            navController.navigate(Routes.HOME) {
                                popUpTo(navController.graph.findStartDestination().id)
                            }
                        },
                    )
                }
            }
        }
    }
}
