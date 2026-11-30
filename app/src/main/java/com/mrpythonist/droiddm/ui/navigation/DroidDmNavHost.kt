package com.mrpythonist.droiddm.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mrpythonist.droiddm.ui.home.HomeScreen
import com.mrpythonist.droiddm.ui.onboarding.OnboardingScreen
import com.mrpythonist.droiddm.ui.permissions.PermissionsScreen

/**
 * Phase 1 navigation: Onboarding -> Home -> Permissions.
 * The start destination depends on whether onboarding was completed;
 * the download, dashboard and settings destinations arrive with the
 * phases that build them.
 */
@Composable
fun DroidDmNavHost(
    onboardingCompleted: Boolean,
    onOnboardingFinished: () -> Unit,
) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = if (onboardingCompleted) {
            Destination.Home.route
        } else {
            Destination.Onboarding.route
        },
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
            )
        }
        composable(Destination.Permissions.route) {
            PermissionsScreen(onBack = { navController.popBackStack() })
        }
    }
}
