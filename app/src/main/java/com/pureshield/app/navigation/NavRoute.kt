package com.pureshield.app.navigation

sealed class NavRoute(val route: String) {
    data object Onboarding : NavRoute("onboarding")
    data object Home : NavRoute("home")
    data object Apps : NavRoute("apps")
    data object Strict : NavRoute("strict")
    data object Journal : NavRoute("journal")
    data object Panic : NavRoute("panic")
    data object Settings : NavRoute("settings")
}
