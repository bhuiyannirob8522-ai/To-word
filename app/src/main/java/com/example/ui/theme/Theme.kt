package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val VibeKeyDarkColorScheme = darkColorScheme(
    primary = AcidLime,
    onPrimary = AcidLimeDark,
    primaryContainer = AcidLimeContainer,
    onPrimaryContainer = AcidLime,
    secondary = SkyCyan,
    onSecondary = SkyCyanDark,
    secondaryContainer = SkyCyanContainer,
    onSecondaryContainer = SkyCyan,
    tertiary = CoralMagenta,
    onTertiary = CoralMagentaDark,
    tertiaryContainer = CoralMagentaContainer,
    onTertiaryContainer = CoralMagenta,
    background = ObsidianCanvas,
    onBackground = InkWhite,
    surface = GraphiteSurface,
    onSurface = InkWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteElevated,
    surfaceContainerHigh = GraphiteHigh,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = HairlineSubtle,
    error = ErrorRed,
    onError = CoralMagentaDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorRed
)

private val VibeKeyLightColorScheme = lightColorScheme(
    primary = LightLimePrimary,
    onPrimary = LightSurface,
    primaryContainer = LightLimeContainer,
    onPrimaryContainer = LightLimePrimary,
    secondary = LightCyanSecondary,
    onSecondary = LightSurface,
    secondaryContainer = LightCyanContainer,
    onSecondaryContainer = LightCyanSecondary,
    tertiary = LightCoralTertiary,
    onTertiary = LightSurface,
    tertiaryContainer = LightCoralContainer,
    onTertiaryContainer = LightCoralTertiary,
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
