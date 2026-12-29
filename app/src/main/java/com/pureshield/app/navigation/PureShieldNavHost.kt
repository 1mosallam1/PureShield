package com.pureshield.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pureshield.app.R
import com.pureshield.app.ui.apps.AppBlockerScreen
import com.pureshield.app.ui.dashboard.DashboardScreen
import com.pureshield.app.ui.journal.UrgeJournalScreen
import com.pureshield.app.ui.onboarding.OnboardingWizardScreen
import com.pureshield.app.ui.panic.PanicScreen
import com.pureshield.app.ui.settings.SettingsScreen
import com.pureshield.app.ui.strict.StrictModeScreen

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

@Composable
fun PureShieldNavHost(startDestination: String) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = listOf(
        BottomNavTab(NavRoute.Home.route, R.string.nav_dashboard, Icons.Rounded.Home),
        BottomNavTab(NavRoute.Apps.route, R.string.nav_apps, Icons.Rounded.Apps),
        BottomNavTab(NavRoute.Strict.route, R.string.nav_strict, Icons.Rounded.Lock),
        BottomNavTab(NavRoute.Journal.route, R.string.nav_journal, Icons.Rounded.Book)
    )

    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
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
                DashboardScreen(
                    onOpenOnboarding = { navController.navigate(NavRoute.Onboarding.route) },
                    onOpenPanic = { navController.navigate(NavRoute.Panic.route) },
                    onOpenStrictMode = { navController.navigate(NavRoute.Strict.route) },
                    onOpenSettings = { navController.navigate(NavRoute.Settings.route) }
                )
            }
            composable(NavRoute.Apps.route) {
                AppBlockerScreen()
            }
            composable(NavRoute.Strict.route) {
                StrictModeScreen()
            }
            composable(NavRoute.Journal.route) {
                UrgeJournalScreen()
            }
            composable(NavRoute.Panic.route) {
                PanicScreen(onBack = { navController.popBackStack() })
            }
            composable(NavRoute.Settings.route) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
