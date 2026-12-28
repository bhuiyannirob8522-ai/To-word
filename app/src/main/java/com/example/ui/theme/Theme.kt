package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT
}

data class ActiveVisualConfig(
    val preset: VibeThemePreset = VibeThemeCatalog.ridmikBlack,
    val accent: VibeAccent = VibeThemeCatalog.ridmikCyan,
    val buttonHapticsEnabled: Boolean = true
)

val LocalVibeVisualConfig = compositionLocalOf { ActiveVisualConfig() }

@Composable
fun VibeKeyTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    themePresetId: String = "black",
    accentId: String = "cyan",
    buttonHapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    // Locked unconditionally to pure OLED black + Ridmik cyan accent (#29B6F6)
    val effectivePreset = VibeThemeCatalog.ridmikBlack
    val accent = VibeThemeCatalog.ridmikCyan

    val colorScheme = darkColorScheme(
        primary = accent.darkColor,
        onPrimary = accent.onDarkColor,
        primaryContainer = Color(0xFF0A2A38),
        onPrimaryContainer = accent.darkColor,
        secondary = effectivePreset.inkMuted,
        onSecondary = effectivePreset.canvas,
        secondaryContainer = effectivePreset.high,
        onSecondaryContainer = effectivePreset.ink,
        tertiary = Color(0xFF4FC3F7),
        onTertiary = accent.onDarkColor,
        tertiaryContainer = effectivePreset.elevated,
        onTertiaryContainer = effectivePreset.ink,
        background = effectivePreset.canvas,
        onBackground = effectivePreset.ink,
        surface = effectivePreset.surface,
        onSurface = effectivePreset.ink,
        surfaceVariant = effectivePreset.elevated,
        onSurfaceVariant = effectivePreset.inkMuted,
        surfaceContainerLowest = effectivePreset.canvas,
        surfaceContainerLow = effectivePreset.surface,
        surfaceContainer = effectivePreset.elevated,
        surfaceContainerHigh = effectivePreset.high,
        surfaceContainerHighest = effectivePreset.border,
        outline = effectivePreset.border,
        outlineVariant = effectivePreset.high,
        error = Color(0xFFFF5252),
        onError = Color(0xFF2B0000),
        errorContainer = Color(0xFF331111),
        onErrorContainer = Color(0xFFFFCDD2)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalVibeVisualConfig provides ActiveVisualConfig(
            preset = effectivePreset,
            accent = accent,
            buttonHapticsEnabled = buttonHapticsEnabled
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = VibeKeyShapes,
            content = content
        )
    }
}
