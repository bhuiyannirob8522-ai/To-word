package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val VibeKeyDarkColorScheme = darkColorScheme(
    primary = CalmBlue,
    onPrimary = CalmBlueOnDark,
    primaryContainer = CalmBlueContainerDark,
    onPrimaryContainer = CalmBlue,
    secondary = SoftSlate,
    onSecondary = SoftSlateOnDark,
    secondaryContainer = SoftSlateContainerDark,
    onSecondaryContainer = InkWhite,
    tertiary = MutedTeal,
    onTertiary = MutedTealOnDark,
    tertiaryContainer = MutedTealContainerDark,
    onTertiaryContainer = MutedTeal,
    background = DarkCanvas,
    onBackground = InkWhite,
    surface = DarkSurface,
    onSurface = InkWhite,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkElevated,
    surfaceContainerHigh = DarkHigh,
    surfaceContainerHighest = DarkBorder,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle,
    error = ErrorSoftDark,
    onError = ErrorContainerDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorSoftDark
)

private val VibeKeyLightColorScheme = lightColorScheme(
    primary = LightCalmBlue,
    onPrimary = LightSurface,
    primaryContainer = LightCalmBlueContainer,
    onPrimaryContainer = LightCalmBlue,
    secondary = LightSoftSlate,
    onSecondary = LightSurface,
    secondaryContainer = LightSoftSlateContainer,
    onSecondaryContainer = LightInk,
    tertiary = LightMutedTeal,
    onTertiary = LightSurface,
    tertiaryContainer = LightMutedTealContainer,
    onTertiaryContainer = LightMutedTeal,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightCanvas,
    surfaceContainer = LightElevated,
    surfaceContainerHigh = LightHigh,
    surfaceContainerHighest = LightBorder,
    outline = LightBorder,
    outlineVariant = LightHigh,
    error = LightError,
    onError = LightSurface,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightError
)

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT
}

@Composable
fun VibeKeyTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }
    val colorScheme = if (darkTheme) VibeKeyDarkColorScheme else VibeKeyLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = VibeKeyShapes,
        content = content
    )
}
