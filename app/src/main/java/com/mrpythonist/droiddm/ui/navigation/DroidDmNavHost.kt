package com.mrpythonist.droiddm.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.ui.downloads.DownloadDetailsScreen
import com.mrpythonist.droiddm.ui.downloads.DownloadsScreen
import com.mrpythonist.droiddm.ui.home.HomeScreen
import com.mrpythonist.droiddm.ui.onboarding.OnboardingScreen
import com.mrpythonist.droiddm.ui.permissions.PermissionsScreen
import com.mrpythonist.droiddm.ui.settings.PrivacyScreen
import com.mrpythonist.droiddm.ui.settings.SettingsScreen

/**
 * Phase 6 navigation: Onboarding -> Dashboard (Home) -> Permissions,
 * plus the bottom-bar destinations Downloads and Settings, and the
 * per-download Details screen.
 *
 * The bottom bar is text-only on purpose: the app has no icon set,
 * and adding a material-icons dependency for three glyphs would cost
 * APK size for nothing. The three destinations are the app's three
 * jobs — see what is happening, see the downloads, change settings —
 * and the labels are the navigation, spoken and visible.
 */
@Composable
fun DroidDmNavHost(
    onboardingCompleted: Boolean,
    onOnboardingFinished: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in setOf(
        Destination.Home.route,
        Destination.Downloads.route,
        Destination.Settings.route,
    )

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    for (destination in bottomBarDestinations) {
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            // Text as the icon slot: no icon dependency.
                            icon = { Text(stringResource(bottomBarLabel(destination))) },
                            label = { Text(stringResource(bottomBarLabel(destination))) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (onboardingCompleted) {
                Destination.Home.route
            } else {
                Destination.Onboarding.route
            },
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.Onboarding.route) {
                OnboardingScreen(
                    onFinish = {
                        onOnboardingFinished()
                        navController.navigate(Destination.Home.route) {
                            popUpTo(Destination.Onboarding.route) { inclusive = true }
                        }
                    },
                )
            }
            composable(Destination.Home.route) {
                HomeScreen(
                    onOpenPermissions = { navController.navigate(Destination.Permissions.route) },
                    onReplayOnboarding = { navController.navigate(Destination.Onboarding.route) },
                    onOpenDownloads = { navController.navigate(Destination.Downloads.route) },
                    onOpenSettings = { navController.navigate(Destination.Settings.route) },
                    onOpenDetails = { taskId ->
                        navController.navigate(Destination.Details(taskId).route)
                    },
                )
            }
            composable(Destination.Downloads.route) {
                DownloadsScreen(
                    onOpenDetails = { taskId ->
                        navController.navigate(Destination.Details(taskId).route)
                    },
                )
            }
            composable(
                route = Destination.Details.ROUTE,
                arguments = listOf(
                    navArgument(Destination.Details.ARG_TASK_ID) {
                        type = NavType.StringType
                    },
                ),
            ) { entry ->
                val taskId = entry.arguments?.getString(Destination.Details.ARG_TASK_ID)
                    .orEmpty()
                DownloadDetailsScreen(
                    taskId = taskId,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Destination.Settings.route) {
                SettingsScreen(
                    onOpenPermissions = { navController.navigate(Destination.Permissions.route) },
                    onOpenPrivacy = { navController.navigate(Destination.Privacy.route) },
                    onReplayOnboarding = { navController.navigate(Destination.Onboarding.route) },
                )
            }
            composable(Destination.Privacy.route) {
                PrivacyScreen(onBack = { navController.popBackStack() })
            }
            composable(Destination.Permissions.route) {
                PermissionsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private val bottomBarDestinations = listOf(
    Destination.Home,
    Destination.Downloads,
    Destination.Settings,
)

private fun bottomBarLabel(destination: Destination): Int = when (destination) {
    Destination.Home -> R.string.nav_dashboard
    Destination.Downloads -> R.string.nav_downloads
    Destination.Settings -> R.string.nav_settings
    else -> R.string.nav_dashboard
}
