package com.pureshield.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pureshield.app.ui.home.HomePlaceholderScreen
import com.pureshield.app.ui.onboarding.OnboardingWizardScreen

@Composable
fun PureShieldNavHost(startDestination: String) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(NavRoute.Onboarding.route) {
            OnboardingWizardScreen(
                onComplete = {
                    navController.navigate(NavRoute.Home.route) {
                        popUpTo(NavRoute.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }
        composable(NavRoute.Home.route) {
            HomePlaceholderScreen(
                onOpenOnboarding = {
                    navController.navigate(NavRoute.Onboarding.route)
                }
            )
        }
    }
}
