package com.vibekey.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibekey.desktop.model.ThemeMode

// Exact calm minimal Clay & Glass palette shared with VibeKey Android
val DarkCanvas = Color(0xFF101216)
val DarkSurface = Color(0xFF181B22)
val DarkElevated = Color(0xFF20242D)
val DarkHigh = Color(0xFF282D38)
val DarkBorder = Color(0xFF323846)
val DarkBorderSubtle = Color(0xFF232833)

val CalmBlue = Color(0xFF60A5FA)
val CalmBlueOnDark = Color(0xFF0A192F)
val CalmBlueContainerDark = Color(0xFF172B49)
val SoftSlate = Color(0xFF94A3B8)
val SoftSlateContainerDark = Color(0xFF232A36)
val InkWhite = Color(0xFFF3F5F8)
val InkMuted = Color(0xFF9BA3B4)
val ErrorSoftDark = Color(0xFFEF6C6C)
val ErrorContainerDark = Color(0xFF34181A)

val LightCanvas = Color(0xFFF5F6F8)
val LightSurface = Color(0xFFFFFFFF)
val LightElevated = Color(0xFFECEFF4)
val LightHigh = Color(0xFFE2E6EE)
val LightBorder = Color(0xFFD0D6E2)
val LightCalmBlue = Color(0xFF2563EB)
val LightCalmBlueContainer = Color(0xFFDBEAFE)
val LightSoftSlate = Color(0xFF475569)
val LightInk = Color(0xFF111827)
val LightInkMuted = Color(0xFF5B6476)
val LightError = Color(0xFFDC2626)
val LightErrorContainer = Color(0xFFFEE2E2)

private val VibeDarkScheme = darkColorScheme(
    primary = CalmBlue,
    onPrimary = CalmBlueOnDark,
    primaryContainer = CalmBlueContainerDark,
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = SoftSlate,
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = SoftSlateContainerDark,
    onSecondaryContainer = InkWhite,
    background = DarkCanvas,
    onBackground = InkWhite,
    surface = DarkSurface,
    onSurface = InkWhite,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainer = DarkSurface,
    surfaceContainerLow = DarkCanvas,
    surfaceContainerHigh = DarkElevated,
    surfaceContainerHighest = DarkHigh,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle,
    error = ErrorSoftDark,
    onError = Color(0xFF3B090C),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val VibeLightScheme = lightColorScheme(
    primary = LightCalmBlue,
    onPrimary = Color.White,
    primaryContainer = LightCalmBlueContainer,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = LightSoftSlate,
    onSecondary = Color.White,
    secondaryContainer = LightElevated,
    onSecondaryContainer = LightInk,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightInkMuted,
    surfaceContainer = LightSurface,
    surfaceContainerLow = LightCanvas,
    surfaceContainerHigh = LightElevated,
    surfaceContainerHighest = LightHigh,
    outline = LightBorder,
    outlineVariant = Color(0xFFE5E9F0),
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

data class VibeDesktopTokens(
    val isDark: Boolean,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassRimTop: Color,
    val glassRimBottom: Color,
    val clayTop: Color,
    val clayBottom: Color,
    val clayBorder: Color,
    val ambientGlow: Color
)

val LocalVibeTokens = staticCompositionLocalOf {
    VibeDesktopTokens(
        isDark = true,
        glassFillTop = DarkSurface.copy(alpha = 0.88f),
        glassFillBottom = DarkCanvas.copy(alpha = 0.94f),
        glassRimTop = Color.White.copy(alpha = 0.14f),
        glassRimBottom = Color.White.copy(alpha = 0.04f),
        clayTop = DarkElevated,
        clayBottom = DarkSurface,
        clayBorder = DarkBorder,
        ambientGlow = CalmBlue.copy(alpha = 0.07f)
    )
}

private val DesktopTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    )
)

@Composable
fun VibeKeyDesktopTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = themeMode == ThemeMode.DARK
    val tokens = if (isDark) {
        VibeDesktopTokens(
            isDark = true,
            glassFillTop = DarkSurface.copy(alpha = 0.90f),
            glassFillBottom = Color(0xFF14171D).copy(alpha = 0.94f),
            glassRimTop = Color.White.copy(alpha = 0.13f),
            glassRimBottom = Color.White.copy(alpha = 0.04f),
            clayTop = Color(0xFF232833),
            clayBottom = Color(0xFF1B1F27),
            clayBorder = DarkBorder.copy(alpha = 0.9f),
            ambientGlow = CalmBlue.copy(alpha = 0.08f)
        )
    } else {
        VibeDesktopTokens(
            isDark = false,
            glassFillTop = Color.White.copy(alpha = 0.94f),
            glassFillBottom = Color(0xFFF9FAFC).copy(alpha = 0.90f),
            glassRimTop = Color.White.copy(alpha = 0.95f),
            glassRimBottom = LightBorder.copy(alpha = 0.65f),
            clayTop = Color(0xFFFFFFFF),
            clayBottom = Color(0xFFF1F4F8),
            clayBorder = LightBorder.copy(alpha = 0.85f),
            ambientGlow = LightCalmBlue.copy(alpha = 0.06f)
        )
    }

    CompositionLocalProvider(LocalVibeTokens provides tokens) {
        MaterialTheme(
            colorScheme = if (isDark) VibeDarkScheme else VibeLightScheme,
            typography = DesktopTypography,
            content = content
        )
    }
}

@Composable
fun Modifier.glassPanel(cornerRadius: Dp = 20.dp): Modifier {
    val tokens = LocalVibeTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                listOf(tokens.glassFillTop, tokens.glassFillBottom)
            ),
            shape = shape
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(tokens.glassRimTop, tokens.glassRimBottom)
            ),
            shape = shape
        )
}

@Composable
fun Modifier.claySurface(
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 8.dp
): Modifier {
    val tokens = LocalVibeTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .shadow(
            elevation = if (tokens.isDark) elevation else elevation * 0.65f,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (tokens.isDark) 0.45f else 0.09f),
            spotColor = Color.Black.copy(alpha = if (tokens.isDark) 0.50f else 0.11f)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(listOf(tokens.clayTop, tokens.clayBottom)),
            shape = shape
        )
        .border(width = 1.dp, color = tokens.clayBorder, shape = shape)
}
