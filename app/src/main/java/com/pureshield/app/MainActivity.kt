package com.pureshield.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pureshield.app.navigation.NavRoute
import com.pureshield.app.navigation.PureShieldNavHost
import com.pureshield.app.ui.theme.PureShieldTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PureShieldApp
        val startDestination = if (app.securityPreferences.onboardingCompleted) {
            NavRoute.Home.route
        } else {
            NavRoute.Onboarding.route
        }

        setContent {
            PureShieldTheme {
                PureShieldNavHost(startDestination = startDestination)
            }
        }
    }
}
