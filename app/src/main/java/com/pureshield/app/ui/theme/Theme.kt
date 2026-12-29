package com.pureshield.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PureShieldDarkColors = darkColorScheme(
    primary = ShieldPrimary,
    onPrimary = Color(0xFF022C22),
    primaryContainer = ShieldPrimaryContainer,
    onPrimaryContainer = ShieldTextPrimary,
    secondary = ShieldSecondary,
    onSecondary = Color(0xFF082F49),
    background = ShieldBackground,
    onBackground = ShieldTextPrimary,
    surface = ShieldSurface,
    onSurface = ShieldTextPrimary,
    surfaceVariant = ShieldSurfaceElevated,
    onSurfaceVariant = ShieldTextSecondary,
    error = ShieldError,
    outline = ShieldOutline
)

@Composable
fun PureShieldTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PureShieldDarkColors,
        typography = ShieldTypography,
        content = content
    )
}
