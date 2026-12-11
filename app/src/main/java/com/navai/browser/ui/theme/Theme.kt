package com.navai.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.navai.browser.core.AppThemeMode

private val NavLightColors = lightColorScheme(
    primary = NavCyanDark,
    onPrimary = Color.White,
    secondary = NavTeal,
    onSecondary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline
)

private val NavOledDarkColors = darkColorScheme(
    primary = NavCyan,
    onPrimary = NavNavy,
    secondary = NavTeal,
    onSecondary = Color.White,
    background = OledBackground,
    onBackground = OledOnSurface,
    surface = OledSurface,
    onSurface = OledOnSurface,
    surfaceVariant = OledSurfaceVariant,
    onSurfaceVariant = OledOnSurfaceVariant,
    outline = OledOutline
)

@Composable
fun NavAiBrowserTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.OLED_DARK -> true
    }

    MaterialTheme(
        colorScheme = if (useDark) NavOledDarkColors else NavLightColors,
        typography = NavTypography,
        content = content
    )
}
